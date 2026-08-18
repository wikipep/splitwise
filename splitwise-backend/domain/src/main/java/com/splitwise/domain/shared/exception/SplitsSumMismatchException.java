package com.splitwise.domain.shared.exception;

/** La somma delle quote dovute non corrisponde al totale della spesa. */
public class SplitsSumMismatchException extends DomainException {
    public SplitsSumMismatchException(String message) {
        super(DomainExceptions.SPLITS_SUM_MISMATCH, message);
    }
}
