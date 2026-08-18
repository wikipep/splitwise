package com.splitwise.domain.shared.exception;

/** Rimborso in cui pagante e beneficiario coincidono. */
public class SelfSettlementException extends DomainException {
    public SelfSettlementException(String message) {
        super(DomainExceptions.SELF_SETTLEMENT, message);
    }
}
