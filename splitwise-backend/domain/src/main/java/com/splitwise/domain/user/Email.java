package com.splitwise.domain.user;

import com.splitwise.domain.shared.exception.InvalidGroupStateException;

import java.util.Objects;
import java.util.regex.Pattern;

/** Indirizzo email normalizzato in minuscolo: l'unicita' e' case-insensitive. */
public record Email(String value) {

    private static final Pattern PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    public Email {
        Objects.requireNonNull(value, "value");
        value = value.trim().toLowerCase();
        if (!PATTERN.matcher(value).matches()) {
            throw new InvalidGroupStateException("Indirizzo email non valido: " + value);
        }
    }

    public static Email of(String value) {
        return new Email(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
