package com.splitwise.domain.ledger;

/** Singola differenza fra due versioni di una spesa, per lo storico modifiche. */
public record FieldChange(String field, String oldValue, String newValue) {
}
