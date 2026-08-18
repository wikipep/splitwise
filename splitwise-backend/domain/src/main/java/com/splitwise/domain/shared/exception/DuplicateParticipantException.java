package com.splitwise.domain.shared.exception;

/** Lo stesso utente compare due volte fra i pagatori o fra i beneficiari. */
public class DuplicateParticipantException extends DomainException {
    public DuplicateParticipantException(String message) {
        super(DomainExceptions.DUPLICATE_PARTICIPANT, message);
    }
}
