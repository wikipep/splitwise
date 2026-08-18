package com.splitwise.domain.split.strategy;

import com.splitwise.domain.ledger.Share;
import com.splitwise.domain.ledger.ShareInput;
import com.splitwise.domain.ledger.SplitStrategy;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.shared.exception.InvalidSplitInputException;
import com.splitwise.domain.split.ParticipantInput;
import com.splitwise.domain.split.SplitStrategyCalculator;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Percentuali: la somma deve essere esattamente 100. */
public final class PercentageSplitStrategy implements SplitStrategyCalculator {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    @Override
    public SplitStrategy strategy() {
        return SplitStrategy.PERCENTAGE;
    }

    @Override
    public List<Share> calculate(Money total, List<ParticipantInput> participants) {
        List<BigDecimal> percentages = new ArrayList<>(participants.size());
        for (ParticipantInput participant : participants) {
            if (participant.value() == null) {
                throw new InvalidSplitInputException(
                        "Percentuale mancante per il partecipante " + participant.userId());
            }
            if (participant.value().signum() < 0) {
                throw new InvalidSplitInputException(
                        "Percentuale negativa per il partecipante " + participant.userId());
            }
            percentages.add(participant.value());
        }

        BigDecimal sum = percentages.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(ONE_HUNDRED) != 0) {
            throw new InvalidSplitInputException(
                    "La somma delle percentuali deve essere 100, trovato " + sum.toPlainString());
        }

        List<Money> amounts = total.allocate(percentages);
        List<Share> shares = new ArrayList<>(participants.size());
        for (int i = 0; i < participants.size(); i++) {
            shares.add(Share.of(participants.get(i).userId(), amounts.get(i),
                    ShareInput.of(SplitStrategy.PERCENTAGE, percentages.get(i))));
        }
        return List.copyOf(shares);
    }
}
