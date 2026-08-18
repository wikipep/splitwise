package com.splitwise.application.service.user;

import com.splitwise.application.common.NotFoundException;
import com.splitwise.application.dto.DashboardView;
import com.splitwise.application.dto.UserView;
import com.splitwise.application.port.in.user.GetCurrentUserUseCase;
import com.splitwise.application.port.in.user.GetUserDashboardUseCase;
import com.splitwise.application.port.out.persistence.GroupRepository;
import com.splitwise.application.port.out.persistence.LedgerQueryPort;
import com.splitwise.application.port.out.persistence.UserRepository;
import com.splitwise.application.port.out.system.TransactionRunner;
import com.splitwise.application.service.support.ViewMapper;
import com.splitwise.domain.balance.BalanceCalculator;
import com.splitwise.domain.balance.CurrencyBalances;
import com.splitwise.domain.balance.DebtEdge;
import com.splitwise.domain.group.Group;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.LedgerEntry;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Profilo utente e schermata iniziale.
 * <p>
 * La dashboard e' costruita con una sola lettura del ledger: raggruppare in memoria costa meno di
 * una query per gruppo, e il numero di movimenti che riguardano una persona resta contenuto.
 */
public class UserService implements GetCurrentUserUseCase, GetUserDashboardUseCase {

    private final UserRepository users;
    private final GroupRepository groups;
    private final LedgerQueryPort ledger;
    private final ViewMapper viewMapper;
    private final TransactionRunner transaction;

    public UserService(UserRepository users, GroupRepository groups, LedgerQueryPort ledger,
                       ViewMapper viewMapper, TransactionRunner transaction) {
        this.users = users;
        this.groups = groups;
        this.ledger = ledger;
        this.viewMapper = viewMapper;
        this.transaction = transaction;
    }

    @Override
    public UserView current(UserId actor) {
        return UserView.from(load(actor));
    }

    @Override
    public UserView updateProfile(Command command) {
        User user = load(command.actor());
        User updated = transaction.inTransaction(() -> users.save(user.updateProfile(
                command.name(), command.defaultCurrency(), command.avatarUrl(), command.locale())));
        return UserView.from(updated);
    }

    @Override
    public DashboardView dashboard(UserId actor) {
        List<LedgerEntry> entries = ledger.entriesForUser(actor);

        CurrencyBalances overall = BalanceCalculator.netBalances(entries);
        List<Money> positions = overall.forUser(actor);
        List<Money> youAreOwed = positions.stream().filter(Money::isPositive).toList();
        List<Money> youOwe = positions.stream().filter(Money::isNegative).map(Money::negate).toList();

        Map<GroupId, List<LedgerEntry>> byGroup = entries.stream()
                .filter(entry -> entry.groupId().isPresent())
                .collect(Collectors.groupingBy(entry -> entry.groupId().orElseThrow()));

        Map<GroupId, Group> groupsById = groups.findAllByMember(actor).stream()
                .collect(Collectors.toMap(Group::id, group -> group, (a, b) -> a, LinkedHashMap::new));

        List<DashboardView.GroupSummary> groupSummaries = groupsById.values().stream()
                .map(group -> new DashboardView.GroupSummary(group.id(), group.name(),
                        BalanceCalculator.netBalances(byGroup.getOrDefault(group.id(), List.of()))
                                .forUser(actor)))
                .toList();

        return new DashboardView(youAreOwed, youOwe, groupSummaries, friendSummaries(actor, entries));
    }

    /** Posizione verso ciascuna controparte, aggregata su tutti i gruppi e per valuta. */
    private List<DashboardView.FriendSummary> friendSummaries(UserId actor, List<LedgerEntry> entries) {
        Map<UserId, Map<CurrencyCode, Money>> perFriend = new LinkedHashMap<>();

        BalanceCalculator.pairwise(entries).forEach((currency, edges) -> {
            for (DebtEdge edge : edges) {
                if (edge.from().equals(actor)) {
                    accumulate(perFriend, edge.to(), currency, edge.amount().negate());
                } else if (edge.to().equals(actor)) {
                    accumulate(perFriend, edge.from(), currency, edge.amount());
                }
            }
        });

        Map<UserId, User> resolved = viewMapper.resolve(perFriend.keySet());
        List<DashboardView.FriendSummary> summaries = new ArrayList<>();
        perFriend.forEach((friend, amounts) -> {
            List<Money> balances = amounts.values().stream().filter(m -> !m.isZero()).toList();
            if (!balances.isEmpty()) {
                summaries.add(new DashboardView.FriendSummary(viewMapper.ref(friend, resolved), balances));
            }
        });
        return List.copyOf(summaries);
    }

    private void accumulate(Map<UserId, Map<CurrencyCode, Money>> target, UserId friend,
                            CurrencyCode currency, Money amount) {
        target.computeIfAbsent(friend, f -> new LinkedHashMap<>())
                .merge(currency, amount, Money::plus);
    }

    private User load(UserId actor) {
        return users.findById(actor).orElseThrow(() -> NotFoundException.user(actor));
    }
}
