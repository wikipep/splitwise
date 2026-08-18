package com.splitwise.application.common;

/**
 * Errori applicativi che non sono violazioni di invarianti di dominio: risorsa assente,
 * permesso negato, conflitto di versione. Come per il dominio, il {@code code} e' contrattuale.
 */
public abstract class ApplicationException extends RuntimeException {

    private final String code;

    protected ApplicationException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
