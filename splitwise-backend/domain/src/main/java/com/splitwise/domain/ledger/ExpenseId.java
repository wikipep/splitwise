package com.splitwise.domain.ledger;

import java.util.Objects;
import java.util.UUID;

public record ExpenseId(UUID value) {

    public ExpenseId {
        Objects.requireNonNull(value, "value");
    }

    public static ExpenseId of(UUID value) {
        return new ExpenseId(value);
    }

    public static ExpenseId of(String value) {
        return new ExpenseId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
