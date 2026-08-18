package com.splitwise.domain;

import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.user.UserId;

import java.util.UUID;

/** Identificativi stabili e leggibili per i test: l'ordine alfabetico e' anche l'ordine logico. */
public final class DomainFixtures {

    public static final CurrencyCode EUR = CurrencyCode.of("EUR");
    public static final CurrencyCode USD = CurrencyCode.of("USD");
    public static final CurrencyCode JPY = CurrencyCode.of("JPY");

    public static final UserId ALICE = user("a0000000-0000-4000-8000-000000000001");
    public static final UserId BOB = user("b0000000-0000-4000-8000-000000000002");
    public static final UserId CARLA = user("c0000000-0000-4000-8000-000000000003");
    public static final UserId DAVIDE = user("d0000000-0000-4000-8000-000000000004");

    private DomainFixtures() {
    }

    public static UserId user(String uuid) {
        return UserId.of(UUID.fromString(uuid));
    }
}
