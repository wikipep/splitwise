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

/**
 * Parti uguali piu' un supplemento o sconto individuale.
 * <p>
 * E' il caso "abbiamo diviso la cena, ma il dolce l'ho preso solo io": prima si attribuisce a
 * ciascuno il proprio aggiustamento, poi si divide equamente cio' che resta.
 */
public final class AdjustmentSplitStrategy implements SplitStrategyCalculator {

    @Override
    public SplitStrategy strategy() {
        return SplitStrategy.ADJUSTMENT;
    }

    @Override
    public List<Share> calculate(Money total, List<ParticipantInput> participants) {
        List<Money> adjustments = new ArrayList<>(participants.size());
        for (ParticipantInput participant : participants) {
            BigDecimal value = participant.value() == null ? BigDecimal.ZERO : participant.value();
            adjustments.add(Money.of(value, total.currency()));
        }

        Money adjustmentTotal = Money.sum(adjustments, total.currency());
        Money remainder = total.minus(adjustmentTotal);
        if (remainder.isNegative()) {
            throw new InvalidSplitInputException(
                    "La somma degli aggiustamenti (%s) supera il totale della spesa (%s)"
                            .formatted(adjustmentTotal, total));
        }

        List<Money> equalParts = remainder.allocateEqually(participants.size());
        List<Share> shares = new ArrayList<>(participants.size());
        for (int i = 0; i < participants.size(); i++) {
            Money owed = equalParts.get(i).plus(adjustments.get(i));
            if (owed.isNegative()) {
                throw new InvalidSplitInputException(
                        "Lo sconto applicato a %s rende la sua quota negativa (%s)"
                                .formatted(participants.get(i).userId(), owed));
            }
            shares.add(Share.of(participants.get(i).userId(), owed,
                    ShareInput.of(SplitStrategy.ADJUSTMENT, adjustments.get(i).amount())));
        }
        return List.copyOf(shares);
    }
}
