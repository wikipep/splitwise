package com.splitwise.application.service.balance;

import com.splitwise.application.dto.DebtEdgeView;
import com.splitwise.application.dto.GroupBalancesView;
import com.splitwise.application.dto.SimplifiedDebtsView;
import com.splitwise.application.port.in.balance.GetGroupBalancesUseCase;
import com.splitwise.application.port.in.balance.GetSimplifiedDebtsUseCase;
import com.splitwise.application.port.out.persistence.LedgerQueryPort;
import com.splitwise.application.port.out.system.ClockPort;
import com.splitwise.application.service.support.GroupAccess;
import com.splitwise.application.service.support.ViewMapper;
import com.splitwise.domain.balance.Balance;
import com.splitwise.domain.balance.BalanceCalculator;
import com.splitwise.domain.balance.CurrencyBalances;
import com.splitwise.domain.balance.DebtEdge;
import com.splitwise.domain.balance.DebtSimplifier;
import com.splitwise.domain.group.Group;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.LedgerEntry;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Calcolo dei saldi di un gruppo e delle transazioni suggerite per chiudere i conti.
 * <p>
 * I saldi vengono ricalcolati a ogni richiesta a partire dai movimenti. Con gruppi di dimensione
 * realistica il costo e' trascurabile e in cambio si elimina alla radice il rischio di un saldo
 * memorizzato che diverge dalle spese. Quando i volumi lo imporranno, l'ottimizzazione andra'
 * nell'adapter (proiezione materializzata dietro {@code LedgerQueryPort}), non qui.
 */
public class BalanceService implements GetGroupBalancesUseCase, GetSimplifiedDebtsUseCase {

    private static final String ALGORITHM = "GREEDY_MAX_FLOW_HEURISTIC";
    private static final String ALGORITHM_DISABLED = "PAIRWISE_NO_SIMPLIFICATION";

    private final GroupAccess groupAccess;
    private final LedgerQueryPort ledger;
    private final ViewMapper viewMapper;
    private final ClockPort clock;

    public BalanceService(GroupAccess groupAccess, LedgerQueryPort ledger, ViewMapper viewMapper,
                          ClockPort clock) {
        this.groupAccess = groupAccess;
        this.ledger = ledger;
        this.viewMapper = viewMapper;
        this.clock = clock;
    }

    @Override
    public GroupBalancesView balances(UserId actor, GroupId groupId) {
        Group group = groupAccess.requireMembership(groupId, actor);
        return balancesOf(group, actor);
    }

    /** Variante interna: il gruppo e' gia' caricato e l'accesso gia' verificato. */
    public GroupBalancesView balancesOf(Group group, UserId viewer) {
        List<LedgerEntry> entries = ledger.entriesForGroup(group.id());
        CurrencyBalances net = withAllMembers(BalanceCalculator.netBalances(entries), group);
        Map<CurrencyCode, List<DebtEdge>> pairwise = BalanceCalculator.pairwise(entries);

        Map<UserId, User> resolved = viewMapper.resolve(involvedUsers(group, net, pairwise));

        List<GroupBalancesView.CurrencyBalanceView> currencies = net.currencies().stream()
                .map(currency -> new GroupBalancesView.CurrencyBalanceView(
                        currency,
                        net.forCurrency(currency).stream()
                                .map(b -> new GroupBalancesView.BalanceView(
                                        viewMapper.ref(b.userId(), resolved), b.amount()))
                                .toList(),
                        toEdgeViews(pairwise.getOrDefault(currency, List.of()), resolved)))
                .toList();

        return new GroupBalancesView(group.id(), group.simplifyDebts(), clock.now(), currencies,
                net.forUser(viewer));
    }

    @Override
    public SimplifiedDebtsView suggestedSettlements(UserId actor, GroupId groupId) {
        Group group = groupAccess.requireMembership(groupId, actor);
        List<LedgerEntry> entries = ledger.entriesForGroup(groupId);

        CurrencyBalances net = BalanceCalculator.netBalances(entries);
        Map<CurrencyCode, List<DebtEdge>> pairwise = BalanceCalculator.pairwise(entries);
        Map<CurrencyCode, List<DebtEdge>> simplified = DebtSimplifier.simplifyAll(net);

        Map<UserId, User> resolved = viewMapper.resolve(involvedUsers(group, net, simplified));

        List<SimplifiedDebtsView.CurrencySuggestionView> byCurrency = net.currencies().stream()
                .map(currency -> {
                    List<DebtEdge> before = pairwise.getOrDefault(currency, List.of());
                    // Con la semplificazione disattivata l'app deve comunque poter proporre un
                    // pagamento: si restituiscono i debiti a coppie cosi' come sono.
                    List<DebtEdge> proposed = group.simplifyDebts()
                            ? simplified.getOrDefault(currency, List.of())
                            : before;
                    return new SimplifiedDebtsView.CurrencySuggestionView(
                            currency, toEdgeViews(proposed, resolved), before.size(), proposed.size());
                })
                .filter(view -> !view.transactions().isEmpty())
                .toList();

        return new SimplifiedDebtsView(groupId,
                group.simplifyDebts() ? ALGORITHM : ALGORITHM_DISABLED,
                clock.now(), byCurrency);
    }

    private List<DebtEdgeView> toEdgeViews(List<DebtEdge> edges, Map<UserId, User> resolved) {
        return edges.stream()
                .map(e -> new DebtEdgeView(viewMapper.ref(e.from(), resolved),
                        viewMapper.ref(e.to(), resolved), e.amount()))
                .toList();
    }

    /**
     * Include nei saldi anche i membri senza movimenti, con importo zero: la schermata del gruppo
     * deve elencare tutti, non solo chi ha gia' speso qualcosa.
     */
    private CurrencyBalances withAllMembers(CurrencyBalances balances, Group group) {
        List<UserId> members = group.activeMemberIds();
        Map<CurrencyCode, Map<UserId, Money>> completed = new java.util.LinkedHashMap<>();

        for (CurrencyCode currency : balances.currencies()) {
            Map<UserId, Money> perUser = new java.util.LinkedHashMap<>();
            balances.forCurrency(currency).forEach(b -> perUser.put(b.userId(), b.amount()));
            members.forEach(member -> perUser.putIfAbsent(member, Money.zero(currency)));
            completed.put(currency, perUser);
        }
        return CurrencyBalances.of(completed);
    }

    private Set<UserId> involvedUsers(Group group, CurrencyBalances balances,
                                      Map<CurrencyCode, List<DebtEdge>> edges) {
        Set<UserId> ids = new LinkedHashSet<>(group.activeMemberIds());
        balances.currencies().forEach(currency ->
                balances.forCurrency(currency).stream().map(Balance::userId).forEach(ids::add));
        edges.values().forEach(list -> list.forEach(edge -> {
            ids.add(edge.from());
            ids.add(edge.to());
        }));
        List<UserId> ordered = new ArrayList<>(ids);
        ordered.sort(Comparator.naturalOrder());
        return new LinkedHashSet<>(ordered);
    }
}
