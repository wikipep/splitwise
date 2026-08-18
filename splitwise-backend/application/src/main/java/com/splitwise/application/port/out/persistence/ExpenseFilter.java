package com.splitwise.application.port.out.persistence;

import com.splitwise.domain.ledger.ExpenseCategory;
import com.splitwise.domain.user.UserId;

import java.time.LocalDate;

/** Filtri della lista spese. Tutti i campi sono opzionali. */
public record ExpenseFilter(LocalDate from,
                            LocalDate to,
                            ExpenseCategory category,
                            UserId participant,
                            boolean includeDeleted) {

    public static ExpenseFilter none() {
        return new ExpenseFilter(null, null, null, null, false);
    }
}
