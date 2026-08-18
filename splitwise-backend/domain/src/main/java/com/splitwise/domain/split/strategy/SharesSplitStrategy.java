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

/** Quote relative: due quote alla coppia, una al single. Nessun vincolo sulla somma. */
public final class SharesSplitStrategy implements SplitStrategyCalculator {

    @Override
    public SplitStrategy strategy() {
        return SplitStrategy.SHARES;
    }

    @Override
    public List<Share> calculate(Money total, List<ParticipantInput> participants) {
        List<BigDecimal> weights = new ArrayList<>(participants.size());
        for (ParticipantInput participant : participants) {
            if (participant.value() == null) {
                throw new InvalidSplitInputException(
                        "Numero di quote mancante per il partecipante " + participant.userId());
            }
            if (participant.value().signum() < 0) {
                throw new InvalidSplitInputException(
                        "Numero di quote negativo per il partecipante " + participant.userId());
            }
            weights.add(participant.value());
        }
        if (weights.stream().allMatch(w -> w.signum() == 0)) {
            throw new InvalidSplitInputException("Almeno un partecipante deve avere una quota positiva");
        }

        List<Money> amounts = total.allocate(weights);
        List<Share> shares = new ArrayList<>(participants.size());
        for (int i = 0; i < participants.size(); i++) {
            shares.add(Share.of(participants.get(i).userId(), amounts.get(i),
                    ShareInput.of(SplitStrategy.SHARES, weights.get(i))));
        }
        return List.copyOf(shares);
    }
}
