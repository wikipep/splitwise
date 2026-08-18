package com.splitwise.domain.ledger;

import com.splitwise.domain.user.UserId;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** Voce append-only dello storico modifiche di una spesa. */
public record ExpenseRevision(int revisionNo, RevisionType type, UserId actor, Instant at,
                              List<FieldChange> changes) {

    public enum RevisionType {
        CREATED, UPDATED, DELETED, RESTORED
    }

    public ExpenseRevision {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(at, "at");
        changes = changes == null ? List.of() : List.copyOf(changes);
    }
}
