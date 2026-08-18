package com.splitwise.domain.split;

import com.splitwise.domain.user.UserId;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Un partecipante alla suddivisione con il valore inserito dall'utente. Il significato di
 * {@code value} dipende dalla strategia: percentuale, numero di quote, importo esatto,
 * aggiustamento. Per {@code EQUAL} e' assente.
 */
public record ParticipantInput(UserId userId, BigDecimal value) {

    public ParticipantInput {
        Objects.requireNonNull(userId, "userId");
    }

    public static ParticipantInput of(UserId userId) {
        return new ParticipantInput(userId, null);
    }

    public static ParticipantInput of(UserId userId, BigDecimal value) {
        return new ParticipantInput(userId, value);
    }

    public static ParticipantInput of(UserId userId, String value) {
        return new ParticipantInput(userId, new BigDecimal(value));
    }
}
