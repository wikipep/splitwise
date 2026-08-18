package com.splitwise.domain.balance;

import com.splitwise.domain.ledger.LedgerEntry;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.UserId;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Ricava i saldi dal libro mastro.
 * <p>
 * Non esiste alcun saldo persistito da mantenere allineato: il saldo <i>e'</i> la somma dei
 * movimenti. E' la scelta che rende impossibile la deriva contabile, il difetto piu' costoso
 * che un'applicazione di questo tipo possa avere.
 */
public final class BalanceCalculator {

    private BalanceCalculator() {
    }

    /** Saldi netti per valuta. Per ogni valuta la somma dei saldi e' zero. */
    public static CurrencyBalances netBalances(Collection<? extends LedgerEntry> entries) {
        Map<CurrencyCode, Map<UserId, Money>> accumulator = new TreeMap<>();

        for (LedgerEntry entry : entries) {
            if (entry.deleted()) {
                continue;
            }
            Map<UserId, Money> perUser =
                    accumulator.computeIfAbsent(entry.currency(), c -> new LinkedHashMap<>());
            entry.netEffects().forEach((userId, effect) -> perUser.merge(userId, effect, Money::plus));
        }

        return CurrencyBalances.of(accumulator);
    }

    /**
     * Debiti a coppie, cioe' la vista "chi deve a chi" senza semplificazione.
     * <p>
     * L'attribuzione avviene movimento per movimento: dentro una singola spesa ogni debitore
     * viene abbinato ai pagatori di quella spesa. Poi gli archi vengono aggregati e le direzioni
     * opposte compensate, cosi' che A->B 30 e B->A 10 diventino A->B 20.
     */
    public static Map<CurrencyCode, List<DebtEdge>> pairwise(Collection<? extends LedgerEntry> entries) {
        Map<CurrencyCode, Map<UserPair, Money>> accumulator = new TreeMap<>();

        for (LedgerEntry entry : entries) {
            if (entry.deleted()) {
                continue;
            }
            List<Balance> entryBalances = entry.netEffects().entrySet().stream()
                    .map(e -> Balance.of(e.getKey(), e.getValue()))
                    .sorted(Comparator.comparing(Balance::userId))
                    .toList();

            Map<UserPair, Money> perPair =
                    accumulator.computeIfAbsent(entry.currency(), c -> new LinkedHashMap<>());
            for (DebtEdge edge : DebtSimplifier.simplify(entryBalances)) {
                perPair.merge(new UserPair(edge.from(), edge.to()), edge.amount(), Money::plus);
            }
        }

        Map<CurrencyCode, List<DebtEdge>> result = new TreeMap<>();
        accumulator.forEach((currency, perPair) -> result.put(currency, netOut(perPair, currency)));
        return result;
    }

    private static List<DebtEdge> netOut(Map<UserPair, Money> perPair, CurrencyCode currency) {
        Map<UserPair, Money> netted = new LinkedHashMap<>();

        perPair.forEach((pair, amount) -> {
            UserPair reversed = new UserPair(pair.to(), pair.from());
            if (netted.containsKey(reversed)) {
                Money existing = netted.remove(reversed);
                Money difference = existing.minus(amount);
                if (difference.isPositive()) {
                    netted.put(reversed, difference);
                } else if (difference.isNegative()) {
                    netted.put(pair, difference.negate());
                }
            } else {
                netted.merge(pair, amount, Money::plus);
            }
        });

        List<DebtEdge> edges = new ArrayList<>();
        netted.forEach((pair, amount) -> {
            if (amount.isPositive()) {
                edges.add(DebtEdge.of(pair.from(), pair.to(), amount));
            }
        });
        edges.sort(Comparator.comparing(DebtEdge::from).thenComparing(DebtEdge::to));
        return List.copyOf(edges);
    }

    private record UserPair(UserId from, UserId to) {
    }
}
