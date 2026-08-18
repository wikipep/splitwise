package com.splitwise.domain.shared.exception;

/** Importo non rappresentabile: decimali eccedenti, valuta ignota, valore non numerico. */
public class InvalidAmountException extends DomainException {
    public InvalidAmountException(String message) {
        super(DomainExceptions.INVALID_AMOUNT, message);
    }
}
