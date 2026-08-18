package com.splitwise.domain.shared.exception;

/** Operazione su una spesa eliminata (soft delete): va prima ripristinata. */
public class ExpenseDeletedException extends DomainException {
    public ExpenseDeletedException(String message) {
        super(DomainExceptions.EXPENSE_DELETED, message);
    }
}
