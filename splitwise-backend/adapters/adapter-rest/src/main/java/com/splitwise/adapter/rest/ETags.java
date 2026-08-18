package com.splitwise.adapter.rest;

import com.splitwise.application.common.ConcurrencyConflictException;

/** Lettura del valore di versione trasportato da {@code ETag} / {@code If-Match}. */
final class ETags {

    private ETags() {
    }

    static long parseVersion(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            throw new ConcurrencyConflictException("Header If-Match mancante");
        }
        String cleaned = headerValue.trim();
        if (cleaned.startsWith("W/")) {
            cleaned = cleaned.substring(2);
        }
        cleaned = cleaned.replace("\"", "").trim();
        try {
            return Long.parseLong(cleaned);
        } catch (NumberFormatException e) {
            throw new ConcurrencyConflictException("Header If-Match non valido: " + headerValue);
        }
    }
}
