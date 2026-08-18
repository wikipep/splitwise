package com.splitwise.domain.shared.exception;

/**
 * Elenco dei codici di errore di dominio, tenuti insieme perche' sono un contratto:
 * compaiono nelle risposte HTTP e nei test del client mobile.
 */
public final class DomainExceptions {

    public static final String CURRENCY_MISMATCH = "currency-mismatch";
    public static final String INVALID_AMOUNT = "invalid-amount";
    public static final String PAYERS_SUM_MISMATCH = "payers-sum-mismatch";
    public static final String SPLITS_SUM_MISMATCH = "splits-sum-mismatch";
    public static final String INVALID_SPLIT_INPUT = "invalid-split-input";
    public static final String DUPLICATE_PARTICIPANT = "duplicate-participant";
    public static final String NOT_A_GROUP_MEMBER = "not-a-group-member";
    public static final String MEMBER_HAS_OUTSTANDING_BALANCE = "member-has-outstanding-balance";
    public static final String SELF_SETTLEMENT = "self-settlement";
    public static final String EXPENSE_DELETED = "expense-deleted";
    public static final String INVALID_GROUP_STATE = "invalid-group-state";

    private DomainExceptions() {
    }
}
