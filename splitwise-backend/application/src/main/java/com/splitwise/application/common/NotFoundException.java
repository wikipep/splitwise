package com.splitwise.application.common;

public class NotFoundException extends ApplicationException {

    public NotFoundException(String code, String message) {
        super(code, message);
    }

    public static NotFoundException group(Object id) {
        return new NotFoundException("group-not-found", "Gruppo non trovato: " + id);
    }

    public static NotFoundException expense(Object id) {
        return new NotFoundException("expense-not-found", "Spesa non trovata: " + id);
    }

    public static NotFoundException settlement(Object id) {
        return new NotFoundException("settlement-not-found", "Rimborso non trovato: " + id);
    }

    public static NotFoundException user(Object id) {
        return new NotFoundException("user-not-found", "Utente non trovato: " + id);
    }
}
