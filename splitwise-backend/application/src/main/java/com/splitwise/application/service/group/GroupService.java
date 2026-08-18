package com.splitwise.application.service.group;

import com.splitwise.application.common.AccessDeniedException;
import com.splitwise.application.dto.ActivityEntry;
import com.splitwise.application.dto.GroupView;
import com.splitwise.application.port.in.group.CreateGroupUseCase;
import com.splitwise.application.port.in.group.GetGroupUseCase;
import com.splitwise.application.port.in.group.ManageGroupMembersUseCase;
import com.splitwise.application.port.out.event.DomainEventPublisher;
import com.splitwise.application.port.out.persistence.ActivityFeedPort;
import com.splitwise.application.port.out.persistence.GroupRepository;
import com.splitwise.application.port.out.persistence.LedgerQueryPort;
import com.splitwise.application.port.out.persistence.UserRepository;
import com.splitwise.application.port.out.system.ClockPort;
import com.splitwise.application.port.out.system.IdGenerator;
import com.splitwise.application.port.out.system.TransactionRunner;
import com.splitwise.application.service.support.GroupAccess;
import com.splitwise.application.service.support.ViewMapper;
import com.splitwise.domain.balance.BalanceCalculator;
import com.splitwise.domain.balance.CurrencyBalances;
import com.splitwise.domain.group.Group;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.group.GroupMember;
import com.splitwise.domain.group.GroupRole;
import com.splitwise.domain.group.event.GroupEvent;
import com.splitwise.domain.ledger.LedgerEntry;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.Email;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Gestione dei gruppi e delle appartenenze.
 * <p>
 * Chi viene invitato per email senza avere un account diventa un <i>utente fantasma</i>: puo'
 * comparire nelle spese fin da subito e, quando si registrera' con quella email, si riapproprera'
 * della propria storia senza che nulla vada ricostruito.
 */
public class GroupService implements CreateGroupUseCase, GetGroupUseCase, ManageGroupMembersUseCase {

    private final GroupRepository groups;
    private final UserRepository users;
    private final LedgerQueryPort ledger;
    private final GroupAccess groupAccess;
    private final ActivityFeedPort activityFeed;
    private final DomainEventPublisher events;
    private final TransactionRunner transaction;
    private final ViewMapper viewMapper;
    private final IdGenerator ids;
    private final ClockPort clock;

    public GroupService(GroupRepository groups, UserRepository users, LedgerQueryPort ledger,
                        GroupAccess groupAccess, ActivityFeedPort activityFeed,
                        DomainEventPublisher events, TransactionRunner transaction,
                        ViewMapper viewMapper, IdGenerator ids, ClockPort clock) {
        this.groups = groups;
        this.users = users;
        this.ledger = ledger;
        this.groupAccess = groupAccess;
        this.activityFeed = activityFeed;
        this.events = events;
        this.transaction = transaction;
        this.viewMapper = viewMapper;
        this.ids = ids;
        this.clock = clock;
    }

    @Override
    public GroupView create(Command command) {
        Instant now = clock.now();

        Group created = transaction.inTransaction(() -> {
            Group group = Group.create(GroupId.of(ids.newId()), command.name(), command.type(),
                    command.defaultCurrency(), command.simplifyDebts(), command.actor(), now);

            for (MemberInvite invite : command.invites()) {
                User member = resolveOrCreateGhost(invite.name(), invite.email(),
                        command.defaultCurrency(), now);
                if (!member.id().equals(command.actor())) {
                    group = group.addMember(member.id(), GroupRole.MEMBER, now);
                }
            }

            Group saved = groups.save(group);
            events.publish(new GroupEvent.Created(saved.id(), command.actor(), saved.name(), now));
            activityFeed.record(activity(command.actor(), saved, "group.created",
                    "ha creato il gruppo \"%s\"".formatted(saved.name()), now));
            return saved;
        });

        return toView(created, command.actor(), balancesOf(created.id()));
    }

    @Override
    public GroupView get(UserId actor, GroupId groupId) {
        Group group = groupAccess.requireMembership(groupId, actor);
        return toView(group, actor, balancesOf(groupId));
    }

    @Override
    public List<GroupView> listForUser(UserId actor) {
        List<Group> userGroups = groups.findAllByMember(actor);

        // Un solo accesso al ledger per tutta la lista: i saldi vengono poi raggruppati in memoria.
        Map<GroupId, List<LedgerEntry>> entriesByGroup = ledger.entriesForUser(actor).stream()
                .filter(entry -> entry.groupId().isPresent())
                .collect(Collectors.groupingBy(entry -> entry.groupId().orElseThrow()));

        return userGroups.stream()
                .map(group -> toView(group, actor, BalanceCalculator.netBalances(
                        entriesByGroup.getOrDefault(group.id(), List.of()))))
                .toList();
    }

    @Override
    public GroupView addMember(AddMemberCommand command) {
        Group group = groupAccess.requireMembership(command.groupId(), command.actor());
        Instant now = clock.now();

        Group updated = transaction.inTransaction(() -> {
            User member = resolveOrCreateGhost(command.name(), command.email(),
                    group.defaultCurrency(), now);
            Group withMember = groups.save(group.addMember(member.id(), GroupRole.MEMBER, now));
            events.publish(new GroupEvent.MemberAdded(withMember.id(), command.actor(), member.id(), now));
            activityFeed.record(activity(command.actor(), withMember, "group.member_added",
                    "ha aggiunto %s al gruppo".formatted(member.name()), now));
            return withMember;
        });

        return toView(updated, command.actor(), balancesOf(updated.id()));
    }

    @Override
    public GroupView removeMember(UserId actor, GroupId groupId, UserId member) {
        Group group = groupAccess.requireMembership(groupId, actor);
        requireOwnerOrSelf(group, actor, member);
        Instant now = clock.now();

        // I saldi del membro sono la precondizione dell'operazione: li calcola l'application layer
        // e li passa all'aggregato, che decide.
        CurrencyBalances balances = balancesOf(groupId);
        List<Money> memberBalances = balances.forUser(member);

        Group updated = transaction.inTransaction(() -> {
            Group withoutMember = groups.save(group.removeMember(member, memberBalances, now));
            events.publish(new GroupEvent.MemberRemoved(withoutMember.id(), actor, member, now));
            Map<UserId, User> resolved = viewMapper.resolve(List.of(member));
            activityFeed.record(activity(actor, withoutMember, "group.member_removed",
                    "ha rimosso %s dal gruppo".formatted(viewMapper.ref(member, resolved).name()), now));
            return withoutMember;
        });

        return toView(updated, actor, balancesOf(groupId));
    }

    @Override
    public GroupView updateSettings(UpdateSettingsCommand command) {
        Group group = groupAccess.requireMembership(command.groupId(), command.actor());

        Group updated = transaction.inTransaction(() -> groups.save(group.updateSettings(
                command.name(), command.defaultCurrency(), command.simplifyDebts())));

        return toView(updated, command.actor(), balancesOf(updated.id()));
    }

    private void requireOwnerOrSelf(Group group, UserId actor, UserId member) {
        boolean isOwner = group.activeMember(actor)
                .map(m -> m.role() == GroupRole.OWNER)
                .orElse(false);
        if (!isOwner && !actor.equals(member)) {
            throw new AccessDeniedException("Solo un proprietario puo' rimuovere un altro membro");
        }
    }

    private User resolveOrCreateGhost(String name, String email, CurrencyCode currency, Instant now) {
        Email address = Email.of(email);
        return users.findByEmail(address).orElseGet(() -> users.save(
                User.ghost(UserId.of(ids.newId()),
                        name == null || name.isBlank() ? address.value() : name,
                        address, currency, now)));
    }

    private CurrencyBalances balancesOf(GroupId groupId) {
        return BalanceCalculator.netBalances(ledger.entriesForGroup(groupId));
    }

    private GroupView toView(Group group, UserId viewer, CurrencyBalances balances) {
        Set<UserId> memberIds = new LinkedHashSet<>(group.activeMemberIds());
        Map<UserId, User> resolved = viewMapper.resolve(memberIds);

        List<GroupView.MemberView> members = group.activeMembers().stream()
                .sorted(Comparator.comparing(GroupMember::joinedAt))
                .map(m -> new GroupView.MemberView(viewMapper.ref(m.userId(), resolved), m.role(), m.joinedAt()))
                .toList();

        return new GroupView(group.id(), group.name(), group.type(), group.defaultCurrency(),
                group.simplifyDebts(), members, new ArrayList<>(balances.forUser(viewer)),
                group.createdAt());
    }

    private ActivityEntry activity(UserId actor, Group group, String type, String what, Instant now) {
        Map<UserId, User> resolved = viewMapper.resolve(List.of(actor));
        return new ActivityEntry(ids.newId(), actor, group.id(), "GROUP", group.id().toString(), type,
                "%s %s".formatted(viewMapper.ref(actor, resolved).name(), what),
                Map.of("groupId", group.id().toString()), now);
    }
}
