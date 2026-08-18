package com.splitwise.domain.shared;

import com.splitwise.domain.shared.exception.InvalidAmountException;

import java.util.Currency;
import java.util.Objects;

/**
 * Codice valuta ISO-4217 con il numero di decimali significativi.
 * <p>
 * Il numero di decimali non e' una costante 2: JPY e KRW ne hanno 0, KWD e BHD ne hanno 3.
 * Tutta l'aritmetica monetaria del sistema dipende da questo valore.
 */
public record CurrencyCode(String code) implements Comparable<CurrencyCode> {

    public CurrencyCode {
        Objects.requireNonNull(code, "code");
        code = code.trim().toUpperCase();
        if (code.length() != 3) {
            throw new InvalidAmountException("Codice valuta non valido: " + code);
        }
        try {
            Currency.getInstance(code);
        } catch (IllegalArgumentException e) {
            throw new InvalidAmountException("Codice valuta ISO-4217 sconosciuto: " + code);
        }
    }

    public static CurrencyCode of(String code) {
        return new CurrencyCode(code);
    }

    /** Numero di decimali della valuta (EUR = 2, JPY = 0, KWD = 3). */
    public int minorUnits() {
        int digits = Currency.getInstance(code).getDefaultFractionDigits();
        // Le "valute" senza unita' minori definite (es. XXX) vengono trattate come intere.
        return Math.max(digits, 0);
    }

    @Override
    public int compareTo(CurrencyCode other) {
        return this.code.compareTo(other.code);
    }

    @Override
    public String toString() {
        return code;
    }
}
