package com.splitwise.domain.split;

import com.splitwise.domain.ledger.Share;
import com.splitwise.domain.ledger.SplitStrategy;
import com.splitwise.domain.shared.Money;

import java.util.List;

/** Una strategia di suddivisione. Pura: stessi input, stesso output, nessun I/O. */
public interface SplitStrategyCalculator {

    SplitStrategy strategy();

    /**
     * @param participants gia' ordinati in modo stabile dal {@link SplitCalculator}, cosi' che
     *                     l'assegnazione delle unita' minori residue non dipenda dall'ordine
     *                     in cui il client ha compilato il form
     */
    List<Share> calculate(Money total, List<ParticipantInput> participants);
}
