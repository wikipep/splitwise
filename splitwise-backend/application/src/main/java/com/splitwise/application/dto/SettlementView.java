package com.splitwise.application.dto;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.SettlementId;
import com.splitwise.domain.ledger.SettlementMethod;
import com.splitwise.domain.shared.Money;

import java.time.Instant;
import java.time.LocalDate;

public record SettlementView(SettlementId id,
                             GroupId groupId,
                             UserRef from,
                             UserRef to,
                             Money amount,
                             LocalDate settledOn,
                             SettlementMethod method,
                             String notes,
                             Instant createdAt,
                             boolean deleted) {
}
