package com.splitwise.application.dto;

import com.splitwise.domain.shared.Money;

/** "{@code from} paga {@code amount} a {@code to}". */
public record DebtEdgeView(UserRef from, UserRef to, Money amount) {
}
