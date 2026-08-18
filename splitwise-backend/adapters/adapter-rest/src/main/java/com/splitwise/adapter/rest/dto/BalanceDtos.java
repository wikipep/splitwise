package com.splitwise.adapter.rest.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class BalanceDtos {

    private BalanceDtos() {
    }

    /**
     * Saldi con una sezione per valuta e nessun totale complessivo: sommare valute diverse
     * imporrebbe un tasso di cambio che nessuno dei partecipanti ha concordato.
     */
    public record GroupBalancesResponse(UUID groupId,
                                        boolean simplifyDebts,
                                        Instant calculatedAt,
                                        List<CurrencyBalanceResponse> currencies,
                                        List<MoneyDto> viewerSummary) {
    }

    public record CurrencyBalanceResponse(String currency,
                                          List<BalanceResponse> net,
                                          List<DebtEdgeResponse> pairwise) {
    }

    public record BalanceResponse(UserRefDto user, MoneyDto amount) {
    }

    public record DebtEdgeResponse(UserRefDto from, UserRefDto to, MoneyDto amount) {
    }

    public record SimplifiedDebtsResponse(UUID groupId,
                                          String algorithm,
                                          Instant generatedAt,
                                          List<CurrencySuggestionResponse> byCurrency) {
    }

    public record CurrencySuggestionResponse(String currency,
                                             List<DebtEdgeResponse> transactions,
                                             int transactionCountBefore,
                                             int transactionCountAfter) {
    }
}
