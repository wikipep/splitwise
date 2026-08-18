package com.splitwise.domain.split.strategy;

import com.splitwise.domain.ledger.Share;
import com.splitwise.domain.ledger.ShareInput;
import com.splitwise.domain.ledger.SplitStrategy;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.shared.exception.InvalidSplitInputException;
import com.splitwise.domain.shared.exception.SplitsSumMismatchException;
import com.splitwise.domain.split.ParticipantInput;
import com.splitwise.domain.split.SplitStrategyCalculator;

import java.util.ArrayList;
import java.util.List;

/**
 * Importi esatti. E' l'unica strategia in cui il client decide i centesimi: il server si limita a
 * verificare che la somma torni, senza correggere nulla.
 */
public final class ExactAmountSplitStrategy implements SplitStrategyCalculator {

    @Override
    public SplitStrategy strategy() {
        return SplitStrategy.EXACT_AMOUNTS;
    }

    @Override
    public List<Share> calculate(Money total, List<ParticipantInput> participants) {
        List<Share> shares = new ArrayList<>(participants.size());
        for (ParticipantInput participant : participants) {
            if (participant.value() == null) {
                throw new InvalidSplitInputException(
                        "Importo mancante per il partecipante " + participant.userId());
            }
            Money owed = Money.of(participant.value(), total.currency());
            if (owed.isNegative()) {
                throw new InvalidSplitInputException(
                        "Importo negativo per il partecipante " + participant.userId());
            }
            shares.add(Share.of(participant.userId(), owed,
                    ShareInput.of(SplitStrategy.EXACT_AMOUNTS, participant.value())));
        }

        Money sum = Money.sum(shares.stream().map(Share::owed).toList(), total.currency());
        if (!sum.equals(total)) {
            throw new SplitsSumMismatchException(
                    "Totale %s, somma degli importi esatti %s".formatted(total, sum));
        }
        return List.copyOf(shares);
    }
}
