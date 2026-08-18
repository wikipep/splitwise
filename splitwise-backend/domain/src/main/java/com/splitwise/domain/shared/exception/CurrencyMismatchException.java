package com.splitwise.domain.shared.exception;

/** Operazione fra importi di valute diverse: nel dominio non esiste conversione implicita. */
public class CurrencyMismatchException extends DomainException {
    public CurrencyMismatchException(String message) {
        super(DomainExceptions.CURRENCY_MISMATCH, message);
    }
}
