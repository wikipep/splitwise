package com.splitwise.application.dto;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.ExpenseCategory;
import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.ledger.ShareInput;
import com.splitwise.domain.ledger.SplitStrategy;
import com.splitwise.domain.shared.Money;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Rappresentazione applicativa di una spesa.
 * <p>
 * Include {@code netEffect} - quanto ciascun partecipante ha messo in piu' o in meno rispetto a
 * quanto gli spetta - cosi' che l'app possa aggiornare i saldi in lista senza una seconda chiamata.
 */
public record ExpenseView(ExpenseId id,
                          GroupId groupId,
                          String description,
                          String notes,
                          Money total,
                          LocalDate date,
                          ExpenseCategory category,
                          SplitStrategy splitStrategy,
                          List<PayerView> payers,
                          List<ShareView> splits,
                          List<AmountView> netEffect,
                          long version,
                          UserRef createdBy,
                          Instant createdAt,
                          Instant updatedAt,
                          boolean deleted) {

    public record PayerView(UserRef user, Money amount) {
    }

    public record ShareView(UserRef user, Money owed, ShareInput input) {
    }

    public record AmountView(UserRef user, Money amount) {
    }
}
