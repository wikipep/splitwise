package com.splitwise.domain.shared.exception;

/** Rimozione di un membro con saldo diverso da zero in almeno una valuta. */
public class MemberHasOutstandingBalanceException extends DomainException {
    public MemberHasOutstandingBalanceException(String message) {
        super(DomainExceptions.MEMBER_HAS_OUTSTANDING_BALANCE, message);
    }
}
