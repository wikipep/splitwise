package com.splitwise.adapter.persistence.adapter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;

/**
 * Codifica dei cursori di paginazione.
 * <p>
 * Il cursore e' opaco per il client: e' la posizione dell'ultimo elemento restituito, non un
 * offset. Cosi' l'inserimento di una spesa mentre l'utente scorre non sposta la finestra.
 */
final class Cursors {

    private Cursors() {
    }

    record Position(LocalDate date, Instant createdAt) {
    }

    static String encode(LocalDate date, Instant createdAt) {
        String raw = date + "|" + createdAt.toEpochMilli();
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    static Position decode(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return new Position(null, null);
        }
        try {
            String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|", 2);
            return new Position(LocalDate.parse(parts[0]), Instant.ofEpochMilli(Long.parseLong(parts[1])));
        } catch (RuntimeException e) {
            // Un cursore corrotto non deve far fallire la lista: si riparte dall'inizio.
            return new Position(null, null);
        }
    }

    static String encodeInstant(Instant at) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(String.valueOf(at.toEpochMilli()).getBytes(StandardCharsets.UTF_8));
    }

    static Instant decodeInstant(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            return Instant.ofEpochMilli(Long.parseLong(
                    new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8)));
        } catch (RuntimeException e) {
            return null;
        }
    }
}
