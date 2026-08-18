package com.splitwise.domain.shared;

import com.splitwise.domain.shared.exception.CurrencyMismatchException;
import com.splitwise.domain.shared.exception.InvalidAmountException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    private static final CurrencyCode EUR = CurrencyCode.of("EUR");
    private static final CurrencyCode JPY = CurrencyCode.of("JPY");
    private static final CurrencyCode KWD = CurrencyCode.of("KWD");
    private static final CurrencyCode USD = CurrencyCode.of("USD");

    @Nested
    @DisplayName("Costruzione")
    class Construction {

        @Test
        void normalizza_la_scala_sulla_valuta() {
            assertThat(Money.of("10", EUR).amount()).isEqualByComparingTo("10.00");
            assertThat(Money.of("10", EUR).toString()).isEqualTo("10.00 EUR");
        }

        @Test
        void rifiuta_decimali_non_ammessi_dalla_valuta() {
            assertThatThrownBy(() -> Money.of("10.005", EUR))
                    .isInstanceOf(InvalidAmountException.class);
            assertThatThrownBy(() -> Money.of("100.5", JPY))
                    .isInstanceOf(InvalidAmountException.class);
        }

        @Test
        void supporta_valute_con_zero_e_tre_decimali() {
            assertThat(Money.of("1000", JPY).toMinorUnits()).isEqualTo(BigDecimal.valueOf(1000).toBigInteger());
            assertThat(Money.of("1.234", KWD).toMinorUnits().intValue()).isEqualTo(1234);
        }

        @Test
        void rifiuta_valute_inesistenti() {
            assertThatThrownBy(() -> CurrencyCode.of("XYZ")).isInstanceOf(InvalidAmountException.class);
            assertThatThrownBy(() -> CurrencyCode.of("EU")).isInstanceOf(InvalidAmountException.class);
        }
    }

    @Nested
    @DisplayName("Aritmetica")
    class Arithmetic {

        @Test
        void somma_e_sottrazione_restano_esatte() {
            Money result = Money.of("0.10", EUR).plus(Money.of("0.20", EUR));
            assertThat(result).isEqualTo(Money.of("0.30", EUR));
        }

        @Test
        void vieta_operazioni_fra_valute_diverse() {
            assertThatThrownBy(() -> Money.of("1.00", EUR).plus(Money.of("1.00", USD)))
                    .isInstanceOf(CurrencyMismatchException.class);
        }
    }

    @Nested
    @DisplayName("Ripartizione (largest remainder)")
    class Allocation {

        @Test
        void dieci_euro_fra_tre_persone_non_perde_centesimi() {
            List<Money> shares = Money.of("10.00", EUR).allocateEqually(3);

            assertThat(shares).containsExactly(
                    Money.of("3.34", EUR), Money.of("3.33", EUR), Money.of("3.33", EUR));
            assertThat(Money.sum(shares, EUR)).isEqualTo(Money.of("10.00", EUR));
        }

        @Test
        void ripartisce_per_quote_relative() {
            List<Money> shares = Money.of("120.00", EUR)
                    .allocate(List.of(new BigDecimal("2"), BigDecimal.ONE, BigDecimal.ONE));

            assertThat(shares).containsExactly(
                    Money.of("60.00", EUR), Money.of("30.00", EUR), Money.of("30.00", EUR));
        }

        @Test
        void ripartisce_per_percentuali_con_resto() {
            List<Money> shares = Money.of("100.00", EUR).allocate(List.of(
                    new BigDecimal("33.33"), new BigDecimal("33.33"), new BigDecimal("33.34")));

            assertThat(Money.sum(shares, EUR)).isEqualTo(Money.of("100.00", EUR));
        }

        @Test
        void funziona_su_valuta_senza_decimali() {
            List<Money> shares = Money.of("1000", JPY).allocateEqually(3);

            assertThat(shares).containsExactly(
                    Money.of("334", JPY), Money.of("333", JPY), Money.of("333", JPY));
            assertThat(Money.sum(shares, JPY)).isEqualTo(Money.of("1000", JPY));
        }

        @Test
        void e_deterministica_a_parita_di_input() {
            List<Money> first = Money.of("0.10", EUR).allocateEqually(3);
            List<Money> second = Money.of("0.10", EUR).allocateEqually(3);

            assertThat(first).isEqualTo(second);
            assertThat(first).containsExactly(
                    Money.of("0.04", EUR), Money.of("0.03", EUR), Money.of("0.03", EUR));
        }

        @Test
        void un_peso_nullo_riceve_zero() {
            List<Money> shares = Money.of("30.00", EUR)
                    .allocate(List.of(BigDecimal.ONE, BigDecimal.ZERO, new BigDecimal("2")));

            assertThat(shares).containsExactly(
                    Money.of("10.00", EUR), Money.of("0.00", EUR), Money.of("20.00", EUR));
        }

        @Test
        void rifiuta_pesi_negativi_o_tutti_nulli() {
            Money ten = Money.of("10.00", EUR);
            assertThatThrownBy(() -> ten.allocate(List.of(BigDecimal.ONE, new BigDecimal("-1"))))
                    .isInstanceOf(InvalidAmountException.class);
            assertThatThrownBy(() -> ten.allocate(List.of(BigDecimal.ZERO, BigDecimal.ZERO)))
                    .isInstanceOf(InvalidAmountException.class);
        }

        /**
         * Test in stile property-based con seed fisso: qualunque importo ripartito fra qualunque
         * numero di persone con qualunque peso deve dare una somma esattamente uguale al totale.
         * E' l'invariante da cui dipende la correttezza contabile dell'intero sistema.
         */
        @Test
        void invariante_la_somma_delle_quote_e_sempre_il_totale() {
            Random random = new Random(20260818L);
            List<CurrencyCode> currencies = List.of(EUR, JPY, KWD);

            for (int iteration = 0; iteration < 5_000; iteration++) {
                CurrencyCode currency = currencies.get(random.nextInt(currencies.size()));
                Money total = Money.ofMinorUnits(random.nextInt(1_000_000), currency);
                int people = 1 + random.nextInt(12);

                List<BigDecimal> weights = new java.util.ArrayList<>(people);
                for (int i = 0; i < people; i++) {
                    weights.add(BigDecimal.valueOf(random.nextInt(100)));
                }
                if (weights.stream().allMatch(w -> w.signum() == 0)) {
                    weights.set(0, BigDecimal.ONE);
                }

                List<Money> shares = total.allocate(weights);

                assertThat(shares).hasSize(people);
                assertThat(Money.sum(shares, currency))
                        .as("iterazione %d, totale %s, pesi %s", iteration, total, weights)
                        .isEqualTo(total);
                assertThat(shares).allSatisfy(share -> assertThat(share.isNegative()).isFalse());
            }
        }
    }
}
