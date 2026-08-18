package com.splitwise.domain.split.strategy;

import com.splitwise.domain.ledger.Share;
import com.splitwise.domain.ledger.ShareInput;
import com.splitwise.domain.ledger.SplitStrategy;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.split.ParticipantInput;
import com.splitwise.domain.split.SplitStrategyCalculator;

import java.util.ArrayList;
import java.util.List;

/** Parti uguali: il caso di gran lunga piu' frequente. */
public final class EqualSplitStrategy implements SplitStrategyCalculator {

    @Override
    public SplitStrategy strategy() {
        return SplitStrategy.EQUAL;
    }

    @Override
    public List<Share> calculate(Money total, List<ParticipantInput> participants) {
        List<Money> amounts = total.allocateEqually(participants.size());
        List<Share> shares = new ArrayList<>(participants.size());
        for (int i = 0; i < participants.size(); i++) {
            shares.add(Share.of(participants.get(i).userId(), amounts.get(i), ShareInput.equal()));
        }
        return List.copyOf(shares);
    }
}
