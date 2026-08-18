package com.splitwise.domain.user;

import java.util.Objects;
import java.util.UUID;

/**
 * Identificativo tipizzato. Gli UUID nudi passati come parametri si scambiano fra loro senza che
 * il compilatore protesti: un {@code UserId} al posto di un {@code GroupId} qui non compila.
 */
public record UserId(UUID value) implements Comparable<UserId> {

    public UserId {
        Objects.requireNonNull(value, "value");
    }

    public static UserId of(UUID value) {
        return new UserId(value);
    }

    public static UserId of(String value) {
        return new UserId(UUID.fromString(value));
    }

    @Override
    public int compareTo(UserId other) {
        return value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
