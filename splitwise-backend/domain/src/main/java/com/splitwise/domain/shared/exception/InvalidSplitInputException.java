package com.splitwise.domain.shared.exception;

/** Parametri di suddivisione incoerenti: percentuali diverse da 100, quote nulle, sconti eccessivi. */
public class InvalidSplitInputException extends DomainException {
    public InvalidSplitInputException(String message) {
        super(DomainExceptions.INVALID_SPLIT_INPUT, message);
    }
}
