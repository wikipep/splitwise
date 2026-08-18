package com.splitwise.domain.shared.exception;

/** La somma di quanto pagato dai pagatori non corrisponde al totale della spesa. */
public class PayersSumMismatchException extends DomainException {
    public PayersSumMismatchException(String message) {
        super(DomainExceptions.PAYERS_SUM_MISMATCH, message);
    }
}
