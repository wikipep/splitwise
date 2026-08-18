package com.splitwise.domain.split;

import com.splitwise.domain.ledger.Share;
import com.splitwise.domain.ledger.SplitStrategy;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.shared.exception.DuplicateParticipantException;
import com.splitwise.domain.shared.exception.InvalidSplitInputException;
import com.splitwise.domain.split.strategy.AdjustmentSplitStrategy;
import com.splitwise.domain.split.strategy.EqualSplitStrategy;
import com.splitwise.domain.split.strategy.ExactAmountSplitStrategy;
import com.splitwise.domain.split.strategy.PercentageSplitStrategy;
import com.splitwise.domain.split.strategy.SharesSplitStrategy;
import com.splitwise.domain.user.UserId;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Traduce l'intento di suddivisione in quote monetarie esatte.
 * <p>
 * Punto unico in cui vengono decisi gli arrotondamenti dell'intero sistema. Ordina i partecipanti
 * per identificativo prima di calcolare: cosi' due richieste identiche con i partecipanti in
 * ordine diverso producono gli stessi centesimi, e i test sono riproducibili.
 */
public final class SplitCalculator {

    private final Map<SplitStrategy, SplitStrategyCalculator> strategies;

    public SplitCalculator() {
        this(List.of(
                new EqualSplitStrategy(),
                new ExactAmountSplitStrategy(),
                new PercentageSplitStrategy(),
                new SharesSplitStrategy(),
                new AdjustmentSplitStrategy()));
    }

    public SplitCalculator(List<SplitStrategyCalculator> calculators) {
        Map<SplitStrategy, SplitStrategyCalculator> map = new EnumMap<>(SplitStrategy.class);
        calculators.forEach(c -> map.put(c.strategy(), c));
        this.strategies = Map.copyOf(map);
    }

    public List<Share> calculate(Money total, SplitRequest request) {
        SplitStrategyCalculator calculator = strategies.get(request.strategy());
        if (calculator == null) {
            throw new InvalidSplitInputException("Strategia di suddivisione non supportata: " + request.strategy());
        }
        List<ParticipantInput> participants = normalize(request.participants());
        return calculator.calculate(total, participants);
    }

    private static List<ParticipantInput> normalize(List<ParticipantInput> participants) {
        Set<UserId> distinct = participants.stream()
                .map(ParticipantInput::userId)
                .collect(Collectors.toSet());
        if (distinct.size() != participants.size()) {
            throw new DuplicateParticipantException("Un partecipante compare piu' volte nella suddivisione");
        }
        return participants.stream()
                .sorted(Comparator.comparing(ParticipantInput::userId))
                .toList();
    }
}
