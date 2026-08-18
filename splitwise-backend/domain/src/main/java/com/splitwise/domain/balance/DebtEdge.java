package com.splitwise.domain.balance;

import com.splitwise.domain.shared.Money;
import com.splitwise.domain.shared.exception.InvalidAmountException;
import com.splitwise.domain.shared.exception.SelfSettlementException;
import com.splitwise.domain.user.UserId;

import java.util.Objects;

/** "{@code from} deve {@code amount} a {@code to}": arco del grafo dei debiti. */
public record DebtEdge(UserId from, UserId to, Money amount) {

    public DebtEdge {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(amount, "amount");
        if (from.equals(to)) {
            throw new SelfSettlementException("Un utente non puo' avere un debito verso se stesso");
        }
        if (!amount.isPositive()) {
            throw new InvalidAmountException("Un debito deve avere importo positivo: " + amount);
        }
    }

    public static DebtEdge of(UserId from, UserId to, Money amount) {
        return new DebtEdge(from, to, amount);
    }
}
