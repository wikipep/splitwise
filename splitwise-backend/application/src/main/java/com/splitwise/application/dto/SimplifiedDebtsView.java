package com.splitwise.application.dto;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.shared.CurrencyCode;

import java.time.Instant;
import java.util.List;

public record SimplifiedDebtsView(GroupId groupId,
                                  String algorithm,
                                  Instant generatedAt,
                                  List<CurrencySuggestionView> byCurrency) {

    public record CurrencySuggestionView(CurrencyCode currency,
                                         List<DebtEdgeView> transactions,
                                         int transactionCountBefore,
                                         int transactionCountAfter) {
    }
}
