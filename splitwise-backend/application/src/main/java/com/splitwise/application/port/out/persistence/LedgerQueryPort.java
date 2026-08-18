package com.splitwise.application.port.out.persistence;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.LedgerEntry;
import com.splitwise.domain.user.UserId;

import java.util.List;

/**
 * Lettura dei movimenti ai soli fini del calcolo dei saldi.
 * <p>
 * E' una porta separata dai repository degli aggregati perche' ha un'esigenza diversa: non serve
 * ricostruire spese complete con storico e revisioni, servono importi e partecipanti. Tenerla
 * distinta permette all'adapter di sostituirla, quando i volumi lo richiederanno, con una query
 * aggregata o con una proiezione materializzata, senza toccare i casi d'uso.
 */
public interface LedgerQueryPort {

    List<LedgerEntry> entriesForGroup(GroupId groupId);

    /** Tutti i movimenti che coinvolgono l'utente, in qualunque gruppo. Alimenta la dashboard. */
    List<LedgerEntry> entriesForUser(UserId userId);

    /** Movimenti fra due utenti specifici, dentro e fuori dai gruppi. */
    List<LedgerEntry> entriesBetween(UserId first, UserId second);
}
