package com.splitwise.domain.group;

import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.shared.exception.InvalidGroupStateException;
import com.splitwise.domain.shared.exception.MemberHasOutstandingBalanceException;
import com.splitwise.domain.shared.exception.NotAGroupMemberException;
import com.splitwise.domain.user.UserId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Aggregate root del gruppo di spesa.
 * <p>
 * Il gruppo non conosce le proprie spese: sono un aggregato separato, referenziato per id. Il
 * confine e' voluto — caricare tutte le spese per aggiungere un membro sarebbe insostenibile.
 */
public final class Group {

    private final GroupId id;
    private final String name;
    private final GroupType type;
    private final CurrencyCode defaultCurrency;
    private final boolean simplifyDebts;
    private final List<GroupMember> members;
    private final UserId createdBy;
    private final Instant createdAt;

    private Group(GroupId id, String name, GroupType type, CurrencyCode defaultCurrency,
                  boolean simplifyDebts, List<GroupMember> members, UserId createdBy, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = requireName(name);
        this.type = Objects.requireNonNull(type, "type");
        this.defaultCurrency = Objects.requireNonNull(defaultCurrency, "defaultCurrency");
        this.simplifyDebts = simplifyDebts;
        this.members = List.copyOf(Objects.requireNonNull(members, "members"));
        this.createdBy = Objects.requireNonNull(createdBy, "createdBy");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        validate();
    }

    public static Group create(GroupId id, String name, GroupType type, CurrencyCode defaultCurrency,
                               boolean simplifyDebts, UserId owner, Instant now) {
        return new Group(id, name, type, defaultCurrency, simplifyDebts,
                List.of(GroupMember.active(owner, GroupRole.OWNER, now)), owner, now);
    }

    public static Group restore(GroupId id, String name, GroupType type, CurrencyCode defaultCurrency,
                                boolean simplifyDebts, List<GroupMember> members, UserId createdBy,
                                Instant createdAt) {
        return new Group(id, name, type, defaultCurrency, simplifyDebts, members, createdBy, createdAt);
    }

    private void validate() {
        List<GroupMember> active = activeMembers();
        if (active.isEmpty()) {
            throw new InvalidGroupStateException("Un gruppo deve avere almeno un membro attivo");
        }
        if (active.stream().noneMatch(m -> m.role() == GroupRole.OWNER)) {
            throw new InvalidGroupStateException("Un gruppo deve avere almeno un proprietario attivo");
        }
        Set<UserId> distinct = active.stream().map(GroupMember::userId).collect(Collectors.toSet());
        if (distinct.size() != active.size()) {
            throw new InvalidGroupStateException("Un utente non puo' comparire due volte fra i membri attivi");
        }
    }

    public Group addMember(UserId userId, GroupRole role, Instant now) {
        if (isMember(userId)) {
            throw new InvalidGroupStateException("L'utente e' gia' membro del gruppo");
        }
        List<GroupMember> updated = new ArrayList<>(members);
        // Un ex membro che rientra ottiene una nuova riga: lo storico delle appartenenze resta leggibile.
        updated.add(GroupMember.active(userId, role, now));
        return new Group(id, name, type, defaultCurrency, simplifyDebts, updated, createdBy, createdAt);
    }

    /**
     * Rimuove un membro. I saldi vengono passati dall'application layer: il dominio non interroga
     * repository, ma non per questo rinuncia a far rispettare l'invariante.
     *
     * @param memberBalances saldo del membro in ogni valuta in cui ha movimenti
     */
    public Group removeMember(UserId userId, Collection<Money> memberBalances, Instant now) {
        GroupMember member = activeMember(userId)
                .orElseThrow(() -> new NotAGroupMemberException("Utente non membro del gruppo: " + userId));

        List<Money> outstanding = memberBalances.stream().filter(m -> !m.isZero()).toList();
        if (!outstanding.isEmpty()) {
            throw new MemberHasOutstandingBalanceException(
                    "Il membro %s ha un saldo aperto: %s".formatted(userId, outstanding));
        }

        List<GroupMember> updated = new ArrayList<>(members);
        updated.set(updated.indexOf(member), member.leaving(now));
        return new Group(id, name, type, defaultCurrency, simplifyDebts, updated, createdBy, createdAt);
    }

    public Group updateSettings(String name, CurrencyCode defaultCurrency, Boolean simplifyDebts) {
        return new Group(id,
                name == null ? this.name : name,
                type,
                defaultCurrency == null ? this.defaultCurrency : defaultCurrency,
                simplifyDebts == null ? this.simplifyDebts : simplifyDebts,
                members, createdBy, createdAt);
    }

    public boolean isMember(UserId userId) {
        return activeMember(userId).isPresent();
    }

    public void requireMember(UserId userId) {
        if (!isMember(userId)) {
            throw new NotAGroupMemberException("L'utente %s non e' membro del gruppo %s".formatted(userId, id));
        }
    }

    public void requireMembers(Collection<UserId> userIds) {
        userIds.forEach(this::requireMember);
    }

    public Optional<GroupMember> activeMember(UserId userId) {
        return members.stream().filter(m -> m.isActive() && m.userId().equals(userId)).findFirst();
    }

    public List<GroupMember> activeMembers() {
        return members.stream().filter(GroupMember::isActive).toList();
    }

    public List<UserId> activeMemberIds() {
        return activeMembers().stream().map(GroupMember::userId).toList();
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidGroupStateException("Il nome del gruppo non puo' essere vuoto");
        }
        return name.trim();
    }

    public GroupId id() {
        return id;
    }

    public String name() {
        return name;
    }

    public GroupType type() {
        return type;
    }

    public CurrencyCode defaultCurrency() {
        return defaultCurrency;
    }

    public boolean simplifyDebts() {
        return simplifyDebts;
    }

    public List<GroupMember> members() {
        return members;
    }

    public UserId createdBy() {
        return createdBy;
    }

    public Instant createdAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Group other && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
