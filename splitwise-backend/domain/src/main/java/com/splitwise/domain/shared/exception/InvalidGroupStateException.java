package com.splitwise.domain.shared.exception;

/** Stato di gruppo non ammesso: nessun membro, nessun proprietario, membro duplicato. */
public class InvalidGroupStateException extends DomainException {
    public InvalidGroupStateException(String message) {
        super(DomainExceptions.INVALID_GROUP_STATE, message);
    }
}
