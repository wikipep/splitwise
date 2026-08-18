package com.splitwise.domain.balance;

import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeMap;

/**
 * Riduce il numero di pagamenti necessari a chiudere i conti, senza cambiare la posizione netta
 * di nessuno.
 * <p>
 * Algoritmo: si abbina ripetutamente il maggior creditore con il maggior debitore, trasferendo il
 * minimo fra i due. Costo O(n log n), al piu' n-1 transazioni prodotte.
 * <p>
 * Il minimo assoluto di transazioni e' un problema NP-hard (si riduce a subset-sum): qui, come
 * nelle implementazioni reali, si usa un'euristica. In compenso il risultato e' istantaneo e
 * deterministico - a parita' di importo si sceglie l'utente con identificativo minore, cosi' che
 * due esecuzioni sullo stesso gruppo non propongano pagamenti diversi.
 * <p>
 * La semplificazione avviene <b>dentro ogni singola valuta</b>: importi in valute diverse non si
 * compensano mai, perche' compensarli significherebbe imporre un tasso di cambio a chi paga.
 */
public final class DebtSimplifier {

    private DebtSimplifier() {
    }

    public static Map<CurrencyCode, List<DebtEdge>> simplifyAll(CurrencyBalances balances) {
        Map<CurrencyCode, List<DebtEdge>> result = new TreeMap<>();
        for (CurrencyCode currency : balances.currencies()) {
            result.put(currency, simplify(balances.forCurrency(currency)));
        }
        return result;
    }

    public static List<DebtEdge> simplify(List<Balance> balances) {
        Comparator<Balance> byAmountDescThenId = Comparator
                .comparing((Balance b) -> b.amount().amount()).reversed()
                .thenComparing(Balance::userId);
        Comparator<Balance> byDebtDescThenId = Comparator
                .comparing((Balance b) -> b.amount().amount())
                .thenComparing(Balance::userId);

        PriorityQueue<Balance> creditors = new PriorityQueue<>(byAmountDescThenId);
        PriorityQueue<Balance> debtors = new PriorityQueue<>(byDebtDescThenId);

        for (Balance balance : balances) {
            if (balance.isCreditor()) {
                creditors.add(balance);
            } else if (balance.isDebtor()) {
                debtors.add(balance);
            }
        }

        List<DebtEdge> transactions = new ArrayList<>();
        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            Balance creditor = creditors.poll();
            Balance debtor = debtors.poll();

            Money credit = creditor.amount();
            Money debt = debtor.amount().abs();
            Money transferred = credit.isGreaterThan(debt) ? debt : credit;

            transactions.add(DebtEdge.of(debtor.userId(), creditor.userId(), transferred));

            Money creditorResidual = credit.minus(transferred);
            if (creditorResidual.isPositive()) {
                creditors.add(Balance.of(creditor.userId(), creditorResidual));
            }
            Money debtorResidual = debt.minus(transferred);
            if (debtorResidual.isPositive()) {
                debtors.add(Balance.of(debtor.userId(), debtorResidual.negate()));
            }
        }

        transactions.sort(Comparator.comparing(DebtEdge::from).thenComparing(DebtEdge::to));
        return List.copyOf(transactions);
    }
}
