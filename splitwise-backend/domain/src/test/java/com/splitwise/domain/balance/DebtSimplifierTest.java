package com.splitwise.domain.balance;

import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.UserId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import static com.splitwise.domain.DomainFixtures.ALICE;
import static com.splitwise.domain.DomainFixtures.BOB;
import static com.splitwise.domain.DomainFixtures.CARLA;
import static com.splitwise.domain.DomainFixtures.DAVIDE;
import static com.splitwise.domain.DomainFixtures.EUR;
import static com.splitwise.domain.DomainFixtures.USD;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Semplificazione dei debiti")
class DebtSimplifierTest {

    @Test
    void un_ciclo_si_annulla_completamente() {
        // A deve 20 a B, B deve 20 a C, C deve 20 ad A: nessuno deve nulla a nessuno.
        List<Balance> balances = List.of(
                Balance.of(ALICE, Money.zero(EUR)),
                Balance.of(BOB, Money.zero(EUR)),
                Balance.of(CARLA, Money.zero(EUR)));

        assertThat(DebtSimplifier.simplify(balances)).isEmpty();
    }

    @Test
    void due_debitori_verso_un_creditore() {
        List<Balance> balances = List.of(
                Balance.of(ALICE, Money.of("40.00", EUR)),
                Balance.of(BOB, Money.of("-10.00", EUR)),
                Balance.of(CARLA, Money.of("-30.00", EUR)));

        List<DebtEdge> transactions = DebtSimplifier.simplify(balances);

        assertThat(transactions).containsExactlyInAnyOrder(
                DebtEdge.of(BOB, ALICE, Money.of("10.00", EUR)),
                DebtEdge.of(CARLA, ALICE, Money.of("30.00", EUR)));
    }

    @Test
    void produce_al_massimo_n_meno_uno_pagamenti() {
        List<Balance> balances = List.of(
                Balance.of(ALICE, Money.of("100.00", EUR)),
                Balance.of(BOB, Money.of("-40.00", EUR)),
                Balance.of(CARLA, Money.of("-35.00", EUR)),
                Balance.of(DAVIDE, Money.of("-25.00", EUR)));

        assertThat(DebtSimplifier.simplify(balances)).hasSizeLessThanOrEqualTo(3);
    }

    @Test
    void le_valute_vengono_semplificate_separatamente() {
        CurrencyBalances balances = CurrencyBalances.of(new LinkedHashMap<>(Map.of(
                EUR, Map.of(ALICE, Money.of("20.00", EUR), BOB, Money.of("-20.00", EUR)),
                USD, Map.of(ALICE, Money.of("-15.00", USD), CARLA, Money.of("15.00", USD)))));

        Map<com.splitwise.domain.shared.CurrencyCode, List<DebtEdge>> result =
                DebtSimplifier.simplifyAll(balances);

        assertThat(result.get(EUR)).containsExactly(DebtEdge.of(BOB, ALICE, Money.of("20.00", EUR)));
        assertThat(result.get(USD)).containsExactly(DebtEdge.of(ALICE, CARLA, Money.of("15.00", USD)));
        // Nessun arco fra valute diverse: i 20 EUR non compensano i 15 USD.
        assertThat(result).hasSize(2);
    }

    @Test
    void e_deterministica() {
        List<Balance> balances = List.of(
                Balance.of(ALICE, Money.of("10.00", EUR)),
                Balance.of(BOB, Money.of("10.00", EUR)),
                Balance.of(CARLA, Money.of("-10.00", EUR)),
                Balance.of(DAVIDE, Money.of("-10.00", EUR)));

        assertThat(DebtSimplifier.simplify(balances)).isEqualTo(DebtSimplifier.simplify(balances));
    }

    /**
     * Invariante fondamentale: la semplificazione puo' cambiare chi paga chi, mai quanto ciascuno
     * incassa o sborsa complessivamente.
     */
    @Test
    void invariante_i_saldi_netti_restano_invariati() {
        Random random = new Random(20260818L);

        for (int iteration = 0; iteration < 2_000; iteration++) {
            int people = 2 + random.nextInt(9);
            List<UserId> users = new ArrayList<>();
            for (int i = 0; i < people; i++) {
                users.add(UserId.of(new UUID(0L, i + 1L)));
            }

            // Saldi casuali che sommano a zero: l'ultimo assorbe il residuo.
            List<Balance> balances = new ArrayList<>();
            long running = 0;
            for (int i = 0; i < people - 1; i++) {
                long value = random.nextInt(200_001) - 100_000;
                running += value;
                balances.add(Balance.of(users.get(i), Money.ofMinorUnits(value, EUR)));
            }
            balances.add(Balance.of(users.getLast(), Money.ofMinorUnits(-running, EUR)));

            List<DebtEdge> transactions = DebtSimplifier.simplify(balances);

            Map<UserId, Money> reconstructed = new LinkedHashMap<>();
            users.forEach(u -> reconstructed.put(u, Money.zero(EUR)));
            // Chi paga esce con un saldo pari a quanto sborsa (negativo), chi incassa col positivo:
            // ricostruendo i saldi dalle transazioni proposte si deve tornare esattamente ai saldi di partenza.
            for (DebtEdge edge : transactions) {
                reconstructed.merge(edge.from(), edge.amount().negate(), Money::plus);
                reconstructed.merge(edge.to(), edge.amount(), Money::plus);
            }

            for (Balance balance : balances) {
                assertThat(reconstructed.get(balance.userId()))
                        .as("iterazione %d, utente %s", iteration, balance.userId())
                        .isEqualTo(balance.amount());
            }
            assertThat(transactions).hasSizeLessThan(people);
        }
    }
}
