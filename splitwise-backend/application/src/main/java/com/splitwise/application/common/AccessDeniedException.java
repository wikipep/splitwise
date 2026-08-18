package com.splitwise.application.common;

/** L'utente autenticato non ha titolo per l'operazione richiesta. */
public class AccessDeniedException extends ApplicationException {

    public AccessDeniedException(String message) {
        super("forbidden", message);
    }
}
