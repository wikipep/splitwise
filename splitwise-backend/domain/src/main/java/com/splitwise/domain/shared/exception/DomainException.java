package com.splitwise.domain.shared.exception;

/**
 * Radice delle eccezioni di dominio.
 * <p>
 * Ogni eccezione espone un {@code code} stabile: e' la chiave che l'adapter REST traduce in
 * {@code type} RFC 9457 e che il client mobile usa per scegliere il messaggio da mostrare.
 * I codici fanno parte del contratto pubblico: non vanno cambiati alla leggera.
 */
public abstract class DomainException extends RuntimeException {

    private final String code;

    protected DomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
