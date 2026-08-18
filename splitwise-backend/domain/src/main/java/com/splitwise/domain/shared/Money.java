package com.splitwise.domain.shared;

import com.splitwise.domain.shared.exception.CurrencyMismatchException;
import com.splitwise.domain.shared.exception.InvalidAmountException;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Importo monetario immutabile.
 * <p>
 * Regole non negoziabili:
 * <ul>
 *   <li>mai {@code double}: l'aritmetica IEEE-754 non e' esatta sui decimali;</li>
 *   <li>la scala e' sempre quella della valuta ({@code EUR} -> 2, {@code JPY} -> 0);</li>
 *   <li>costruire un importo con piu' decimali di quelli ammessi e' un errore, non un
 *       arrotondamento silenzioso.</li>
 * </ul>
 */
public record Money(BigDecimal amount, CurrencyCode currency) implements Comparable<Money> {

    private static final MathContext DIVISION_CONTEXT = new MathContext(34, RoundingMode.HALF_UP);

    public Money {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(currency, "currency");
        try {
            amount = amount.setScale(currency.minorUnits(), RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new InvalidAmountException(
                    "L'importo %s ha piu' decimali di quelli ammessi da %s (%d)"
                            .formatted(amount.toPlainString(), currency, currency.minorUnits()));
        }
    }

    public static Money of(BigDecimal amount, CurrencyCode currency) {
        return new Money(amount, currency);
    }

    public static Money of(String amount, CurrencyCode currency) {
        try {
            return new Money(new BigDecimal(amount), currency);
        } catch (NumberFormatException e) {
            throw new InvalidAmountException("Importo non numerico: " + amount);
        }
    }

    public static Money of(String amount, String currency) {
        return of(amount, CurrencyCode.of(currency));
    }

    public static Money zero(CurrencyCode currency) {
        return new Money(BigDecimal.ZERO, currency);
    }

    /** Costruisce un importo a partire dalle unita' minori (centesimi per EUR). */
    public static Money ofMinorUnits(long minorUnits, CurrencyCode currency) {
        return new Money(BigDecimal.valueOf(minorUnits, currency.minorUnits()), currency);
    }

    public Money plus(Money other) {
        requireSameCurrency(other);
        return new Money(amount.add(other.amount), currency);
    }

    public Money minus(Money other) {
        requireSameCurrency(other);
        return new Money(amount.subtract(other.amount), currency);
    }

    public Money negate() {
        return new Money(amount.negate(), currency);
    }

    public Money abs() {
        return new Money(amount.abs(), currency);
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    public boolean isGreaterThan(Money other) {
        return compareTo(other) > 0;
    }

    /** Rappresentazione in unita' minori: 12,34 EUR -> 1234. */
    public BigInteger toMinorUnits() {
        return amount.movePointRight(currency.minorUnits()).toBigIntegerExact();
    }

    /**
     * Ripartisce l'importo secondo i pesi indicati, senza perdere ne' creare unita' minori.
     * <p>
     * Metodo del resto maggiore (<i>largest remainder</i>): a ciascuno spetta la parte intera
     * della propria quota; le unita' minori residue vengono assegnate agli elementi con la
     * frazione piu' alta, con parita' risolta sull'ordine della lista in ingresso.
     * <p>
     * Garanzie: {@code somma(risultato) == this} e determinismo (stessi input -> stesso output).
     *
     * @param weights pesi non negativi, almeno uno strettamente positivo
     */
    public List<Money> allocate(List<BigDecimal> weights) {
        Objects.requireNonNull(weights, "weights");
        if (weights.isEmpty()) {
            throw new InvalidAmountException("Nessun peso da ripartire");
        }
        if (isNegative()) {
            throw new InvalidAmountException("Non e' possibile ripartire un importo negativo");
        }
        BigDecimal weightSum = weights.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (weightSum.signum() <= 0) {
            throw new InvalidAmountException("La somma dei pesi deve essere positiva");
        }
        if (weights.stream().anyMatch(w -> w.signum() < 0)) {
            throw new InvalidAmountException("I pesi non possono essere negativi");
        }

        BigDecimal totalMinor = new BigDecimal(toMinorUnits());
        List<BigDecimal> exactShares = new ArrayList<>(weights.size());
        for (BigDecimal weight : weights) {
            exactShares.add(totalMinor.multiply(weight).divide(weightSum, DIVISION_CONTEXT));
        }

        long[] floors = new long[weights.size()];
        BigInteger assigned = BigInteger.ZERO;
        for (int i = 0; i < exactShares.size(); i++) {
            BigInteger floor = exactShares.get(i).setScale(0, RoundingMode.FLOOR).toBigIntegerExact();
            floors[i] = floor.longValueExact();
            assigned = assigned.add(floor);
        }

        // Unita' minori residue da distribuire: 0 <= remainder < numero di elementi.
        int remainder = toMinorUnits().subtract(assigned).intValueExact();
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < weights.size(); i++) {
            order.add(i);
        }
        order.sort(Comparator
                .comparing((Integer i) -> fractionalPart(exactShares.get(i))).reversed()
                .thenComparing(Comparator.naturalOrder()));
        for (int i = 0; i < remainder; i++) {
            floors[order.get(i)]++;
        }

        List<Money> result = new ArrayList<>(weights.size());
        for (long minor : floors) {
            result.add(Money.ofMinorUnits(minor, currency));
        }
        return List.copyOf(result);
    }

    /** Ripartisce in parti uguali fra {@code parts} destinatari. */
    public List<Money> allocateEqually(int parts) {
        if (parts <= 0) {
            throw new InvalidAmountException("Il numero di quote deve essere positivo");
        }
        List<BigDecimal> weights = new ArrayList<>(parts);
        for (int i = 0; i < parts; i++) {
            weights.add(BigDecimal.ONE);
        }
        return allocate(weights);
    }

    public static Money sum(List<Money> amounts, CurrencyCode currency) {
        Money total = Money.zero(currency);
        for (Money amount : amounts) {
            total = total.plus(amount);
        }
        return total;
    }

    private static BigDecimal fractionalPart(BigDecimal value) {
        return value.subtract(value.setScale(0, RoundingMode.FLOOR));
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "other");
        if (!currency.equals(other.currency)) {
            throw new CurrencyMismatchException(
                    "Operazione fra valute diverse: %s e %s".formatted(currency, other.currency));
        }
    }

    @Override
    public int compareTo(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount);
    }

    @Override
    public String toString() {
        return amount.toPlainString() + " " + currency;
    }
}
