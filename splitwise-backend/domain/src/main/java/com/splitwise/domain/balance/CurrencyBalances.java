package com.splitwise.domain.balance;

import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.UserId;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Saldi raggruppati per valuta.
 * <p>
 * Il tipo esiste per rendere impossibile un errore preciso: sommare euro e dollari. Non esiste
 * alcun metodo che restituisca "il saldo" come singolo importo.
 */
public record CurrencyBalances(Map<CurrencyCode, List<Balance>> byCurrency) {

    public CurrencyBalances {
        Objects.requireNonNull(byCurrency, "byCurrency");
        Map<CurrencyCode, List<Balance>> copy = new TreeMap<>();
        byCurrency.forEach((currency, balances) -> copy.put(currency, List.copyOf(balances)));
        byCurrency = java.util.Collections.unmodifiableMap(copy);
    }

    public static CurrencyBalances empty() {
        return new CurrencyBalances(Map.of());
    }

    public static CurrencyBalances of(Map<CurrencyCode, Map<UserId, Money>> raw) {
        Map<CurrencyCode, List<Balance>> result = new LinkedHashMap<>();
        raw.forEach((currency, balances) -> {
            List<Balance> list = new ArrayList<>();
            balances.forEach((userId, amount) -> list.add(Balance.of(userId, amount)));
            list.sort(Comparator.comparing(Balance::userId));
            result.put(currency, list);
        });
        return new CurrencyBalances(result);
    }

    public List<CurrencyCode> currencies() {
        return List.copyOf(byCurrency.keySet());
    }

    public List<Balance> forCurrency(CurrencyCode currency) {
        return byCurrency.getOrDefault(currency, List.of());
    }

    /** Tutte le posizioni non nulle di un utente, una per valuta. */
    public List<Money> forUser(UserId userId) {
        List<Money> result = new ArrayList<>();
        byCurrency.forEach((currency, balances) -> balances.stream()
                .filter(b -> b.userId().equals(userId))
                .filter(b -> !b.isSettled())
                .forEach(b -> result.add(b.amount())));
        return List.copyOf(result);
    }

    /** Vero se l'utente e' in pari in ogni valuta: precondizione per uscire da un gruppo. */
    public boolean isSettled(UserId userId) {
        return forUser(userId).isEmpty();
    }
}
