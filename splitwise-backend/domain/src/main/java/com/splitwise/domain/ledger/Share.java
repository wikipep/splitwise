package com.splitwise.domain.ledger;

import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.UserId;

import java.util.Objects;

/** Quota di competenza di un utente su una spesa, con l'input originale che l'ha generata. */
public record Share(UserId userId, Money owed, ShareInput input) {

    public Share {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(owed, "owed");
        Objects.requireNonNull(input, "input");
    }

    public static Share of(UserId userId, Money owed, ShareInput input) {
        return new Share(userId, owed, input);
    }
}
