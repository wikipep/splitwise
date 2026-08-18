package com.splitwise.domain.balance;

import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.UserId;

import java.util.Objects;

/** Posizione netta di un utente in una valuta. Positiva = a credito, negativa = a debito. */
public record Balance(UserId userId, Money amount) {

    public Balance {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(amount, "amount");
    }

    public static Balance of(UserId userId, Money amount) {
        return new Balance(userId, amount);
    }

    public boolean isCreditor() {
        return amount.isPositive();
    }

    public boolean isDebtor() {
        return amount.isNegative();
    }

    public boolean isSettled() {
        return amount.isZero();
    }
}
