package com.splitwise.domain.shared.exception;

/** L'utente indicato non e' membro attivo del gruppo. */
public class NotAGroupMemberException extends DomainException {
    public NotAGroupMemberException(String message) {
        super(DomainExceptions.NOT_A_GROUP_MEMBER, message);
    }
}
