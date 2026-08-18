package com.splitwise.domain.split;

import com.splitwise.domain.ledger.SplitStrategy;
import com.splitwise.domain.shared.exception.InvalidSplitInputException;

import java.util.List;
import java.util.Objects;

/** Intento di suddivisione espresso dall'utente, prima della risoluzione in importi. */
public record SplitRequest(SplitStrategy strategy, List<ParticipantInput> participants) {

    public SplitRequest {
        Objects.requireNonNull(strategy, "strategy");
        participants = List.copyOf(Objects.requireNonNull(participants, "participants"));
        if (participants.isEmpty()) {
            throw new InvalidSplitInputException("Serve almeno un partecipante alla suddivisione");
        }
    }
}
