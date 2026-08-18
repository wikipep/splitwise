package com.splitwise.application.dto;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;

import java.time.Instant;
import java.util.List;

/**
 * Saldi di un gruppo, una sezione per valuta.
 * <p>
 * Non esiste un totale complessivo: sommare valute diverse richiederebbe un tasso di cambio che
 * nessuno ha concordato. E' la stessa scelta di Splitwise.
 */
public record GroupBalancesView(GroupId groupId,
                                boolean simplifyDebts,
                                Instant calculatedAt,
                                List<CurrencyBalanceView> currencies,
                                List<Money> viewerSummary) {

    public record CurrencyBalanceView(CurrencyCode currency,
                                      List<BalanceView> net,
                                      List<DebtEdgeView> pairwise) {
    }

    public record BalanceView(UserRef user, Money amount) {
    }
}
