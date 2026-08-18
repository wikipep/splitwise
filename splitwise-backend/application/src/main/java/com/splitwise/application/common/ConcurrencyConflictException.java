package com.splitwise.application.common;

/**
 * Modifica basata su una versione superata: qualcun altro ha gia' aggiornato la stessa spesa.
 * L'adapter REST la traduce in 412, cosi' che il client possa ricaricare e riproporre la modifica.
 */
public class ConcurrencyConflictException extends ApplicationException {

    public ConcurrencyConflictException(String message) {
        super("version-conflict", message);
    }
}
