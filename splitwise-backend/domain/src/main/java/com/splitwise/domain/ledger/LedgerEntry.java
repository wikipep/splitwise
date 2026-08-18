package com.splitwise.domain.ledger;

import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.UserId;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Movimento del libro mastro. Spese e rimborsi sono la stessa cosa vista dal calcolo dei saldi:
 * qualcuno ha messo denaro (<i>contributions</i>), qualcuno ne ha beneficiato (<i>allocations</i>).
 * Il rimborso e' semplicemente il caso in cui chi paga e' uno e chi beneficia e' uno solo.
 */
public interface LedgerEntry {

    /** Gruppo di appartenenza; vuoto per i movimenti diretti fra due amici. */
    java.util.Optional<com.splitwise.domain.group.GroupId> groupId();

    CurrencyCode currency();

    boolean deleted();

    /** Quanto ciascuno ha messo. */
    Map<UserId, Money> contributions();

    /** Quanto a ciascuno e' stato imputato. */
    Map<UserId, Money> allocations();

    /** Effetto netto per utente: messo meno imputato. Positivo = a credito. */
    default Map<UserId, Money> netEffects() {
        Map<UserId, Money> contributions = contributions();
        Map<UserId, Money> allocations = allocations();
        Set<UserId> participants = new LinkedHashSet<>(contributions.keySet());
        participants.addAll(allocations.keySet());

        Map<UserId, Money> net = new HashMap<>();
        Money zero = Money.zero(currency());
        for (UserId participant : participants) {
            net.put(participant, contributions.getOrDefault(participant, zero)
                    .minus(allocations.getOrDefault(participant, zero)));
        }
        return net;
    }
}
