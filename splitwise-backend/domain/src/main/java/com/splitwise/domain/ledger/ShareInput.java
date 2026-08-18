package com.splitwise.domain.ledger;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Il valore inserito dall'utente per una quota (percentuale, numero di quote, aggiustamento).
 * Conservarlo accanto all'importo risolto permette di riaprire il form di modifica esattamente
 * come l'utente l'aveva compilato.
 */
public record ShareInput(SplitStrategy kind, BigDecimal value) {

    public ShareInput {
        Objects.requireNonNull(kind, "kind");
    }

    public static ShareInput equal() {
        return new ShareInput(SplitStrategy.EQUAL, null);
    }

    public static ShareInput of(SplitStrategy kind, BigDecimal value) {
        return new ShareInput(kind, value);
    }
}
