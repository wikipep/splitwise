package com.splitwise.domain.split;

import com.splitwise.domain.ledger.Share;
import com.splitwise.domain.ledger.SplitStrategy;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.shared.exception.DuplicateParticipantException;
import com.splitwise.domain.shared.exception.InvalidSplitInputException;
import com.splitwise.domain.shared.exception.SplitsSumMismatchException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.splitwise.domain.DomainFixtures.ALICE;
import static com.splitwise.domain.DomainFixtures.BOB;
import static com.splitwise.domain.DomainFixtures.CARLA;
import static com.splitwise.domain.DomainFixtures.EUR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Calcolo delle quote")
class SplitCalculatorTest {

    private final SplitCalculator calculator = new SplitCalculator();

    private Map<Object, Money> owedByUser(List<Share> shares) {
        return shares.stream().collect(Collectors.toMap(Share::userId, Share::owed, (a, b) -> a));
    }

    @Test
    void parti_uguali() {
        List<Share> shares = calculator.calculate(Money.of("120.00", EUR),
                new SplitRequest(SplitStrategy.EQUAL,
                        List.of(ParticipantInput.of(ALICE), ParticipantInput.of(BOB), ParticipantInput.of(CARLA))));

        assertThat(owedByUser(shares)).containsOnly(
                Map.entry(ALICE, Money.of("40.00", EUR)),
                Map.entry(BOB, Money.of("40.00", EUR)),
                Map.entry(CARLA, Money.of("40.00", EUR)));
    }

    @Test
    void parti_uguali_con_resto_indivisibile() {
        List<Share> shares = calculator.calculate(Money.of("100.00", EUR),
                new SplitRequest(SplitStrategy.EQUAL,
                        List.of(ParticipantInput.of(ALICE), ParticipantInput.of(BOB), ParticipantInput.of(CARLA))));

        assertThat(Money.sum(shares.stream().map(Share::owed).toList(), EUR))
                .isEqualTo(Money.of("100.00", EUR));
        assertThat(shares.stream().map(Share::owed).map(Money::toString))
                .containsExactlyInAnyOrder("33.34 EUR", "33.33 EUR", "33.33 EUR");
    }

    @Test
    void importi_esatti() {
        List<Share> shares = calculator.calculate(Money.of("50.00", EUR),
                new SplitRequest(SplitStrategy.EXACT_AMOUNTS,
                        List.of(ParticipantInput.of(ALICE, "20.00"), ParticipantInput.of(BOB, "30.00"))));

        assertThat(owedByUser(shares)).containsOnly(
                Map.entry(ALICE, Money.of("20.00", EUR)),
                Map.entry(BOB, Money.of("30.00", EUR)));
    }

    @Test
    void importi_esatti_che_non_tornano_vengono_rifiutati() {
        SplitRequest request = new SplitRequest(SplitStrategy.EXACT_AMOUNTS,
                List.of(ParticipantInput.of(ALICE, "20.00"), ParticipantInput.of(BOB, "29.99")));

        assertThatThrownBy(() -> calculator.calculate(Money.of("50.00", EUR), request))
                .isInstanceOf(SplitsSumMismatchException.class)
                .hasMessageContaining("49.99");
    }

    @Test
    void percentuali() {
        List<Share> shares = calculator.calculate(Money.of("200.00", EUR),
                new SplitRequest(SplitStrategy.PERCENTAGE,
                        List.of(ParticipantInput.of(ALICE, "55"), ParticipantInput.of(BOB, "45"))));

        assertThat(owedByUser(shares)).containsOnly(
                Map.entry(ALICE, Money.of("110.00", EUR)),
                Map.entry(BOB, Money.of("90.00", EUR)));
    }

    @Test
    void percentuali_che_non_fanno_cento_vengono_rifiutate() {
        SplitRequest request = new SplitRequest(SplitStrategy.PERCENTAGE,
                List.of(ParticipantInput.of(ALICE, "60"), ParticipantInput.of(BOB, "45")));

        assertThatThrownBy(() -> calculator.calculate(Money.of("200.00", EUR), request))
                .isInstanceOf(InvalidSplitInputException.class)
                .hasMessageContaining("105");
    }

    @Test
    void quote_relative() {
        List<Share> shares = calculator.calculate(Money.of("120.00", EUR),
                new SplitRequest(SplitStrategy.SHARES,
                        List.of(ParticipantInput.of(ALICE, "2"),
                                ParticipantInput.of(BOB, "1"),
                                ParticipantInput.of(CARLA, "1"))));

        assertThat(owedByUser(shares)).containsOnly(
                Map.entry(ALICE, Money.of("60.00", EUR)),
                Map.entry(BOB, Money.of("30.00", EUR)),
                Map.entry(CARLA, Money.of("30.00", EUR)));
    }

    @Test
    void aggiustamenti_individuali() {
        // Cena da 100: il dolce di Alice costa 10, il resto si divide in tre.
        List<Share> shares = calculator.calculate(Money.of("100.00", EUR),
                new SplitRequest(SplitStrategy.ADJUSTMENT,
                        List.of(ParticipantInput.of(ALICE, "10.00"),
                                ParticipantInput.of(BOB, "0"),
                                ParticipantInput.of(CARLA, "0"))));

        assertThat(owedByUser(shares)).containsOnly(
                Map.entry(ALICE, Money.of("40.00", EUR)),
                Map.entry(BOB, Money.of("30.00", EUR)),
                Map.entry(CARLA, Money.of("30.00", EUR)));
    }

    @Test
    void aggiustamenti_superiori_al_totale_vengono_rifiutati() {
        SplitRequest request = new SplitRequest(SplitStrategy.ADJUSTMENT,
                List.of(ParticipantInput.of(ALICE, "80.00"), ParticipantInput.of(BOB, "40.00")));

        assertThatThrownBy(() -> calculator.calculate(Money.of("100.00", EUR), request))
                .isInstanceOf(InvalidSplitInputException.class);
    }

    @Test
    void il_risultato_non_dipende_dall_ordine_dei_partecipanti() {
        Money total = Money.of("100.00", EUR);
        List<ParticipantInput> ordered =
                List.of(ParticipantInput.of(ALICE), ParticipantInput.of(BOB), ParticipantInput.of(CARLA));
        List<ParticipantInput> shuffled =
                List.of(ParticipantInput.of(CARLA), ParticipantInput.of(ALICE), ParticipantInput.of(BOB));

        Function<List<ParticipantInput>, Map<Object, Money>> run = participants ->
                owedByUser(calculator.calculate(total, new SplitRequest(SplitStrategy.EQUAL, participants)));

        assertThat(run.apply(ordered)).isEqualTo(run.apply(shuffled));
    }

    @Test
    void un_partecipante_ripetuto_viene_rifiutato() {
        SplitRequest request = new SplitRequest(SplitStrategy.EQUAL,
                List.of(ParticipantInput.of(ALICE), ParticipantInput.of(ALICE)));

        assertThatThrownBy(() -> calculator.calculate(Money.of("10.00", EUR), request))
                .isInstanceOf(DuplicateParticipantException.class);
    }
}
