package com.splitwise.domain.ledger;

import com.splitwise.domain.shared.Money;
import com.splitwise.domain.shared.exception.InvalidAmountException;
import com.splitwise.domain.user.UserId;

import java.util.Objects;

/** Quanto ha materialmente anticipato un utente per una spesa. */
public record Payer(UserId userId, Money amount) {

    public Payer {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(amount, "amount");
        if (amount.isNegative()) {
            throw new InvalidAmountException("Un pagatore non puo' anticipare un importo negativo");
        }
    }

    public static Payer of(UserId userId, Money amount) {
        return new Payer(userId, amount);
    }
}
