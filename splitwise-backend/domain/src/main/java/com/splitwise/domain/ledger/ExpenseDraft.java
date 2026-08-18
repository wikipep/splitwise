package com.splitwise.domain.ledger;

import com.splitwise.domain.shared.Money;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Contenuto modificabile di una spesa. Usato sia in creazione sia in modifica, cosi' che le
 * invarianti vengano verificate una volta sola in un solo punto.
 */
public record ExpenseDraft(String description,
                           String notes,
                           Money total,
                           LocalDate date,
                           ExpenseCategory category,
                           SplitStrategy splitStrategy,
                           List<Payer> payers,
                           List<Share> splits) {

    public ExpenseDraft {
        Objects.requireNonNull(total, "total");
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(splitStrategy, "splitStrategy");
        payers = List.copyOf(Objects.requireNonNull(payers, "payers"));
        splits = List.copyOf(Objects.requireNonNull(splits, "splits"));
        category = category == null ? ExpenseCategory.GENERAL : category;
    }
}
