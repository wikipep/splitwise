package com.splitwise.application.dto;

import java.util.List;

/**
 * Esito della registrazione di un rimborso.
 * <p>
 * Contiene i saldi aggiornati per risparmiare all'app un secondo round-trip, e le eventuali
 * segnalazioni non bloccanti: un pagamento superiore al dovuto e' ammesso (genera un credito
 * inverso, come su Splitwise) ma va detto all'utente.
 */
public record RecordSettlementResult(SettlementView settlement,
                                     GroupBalancesView balancesAfter,
                                     List<Warning> warnings) {

    public record Warning(String code, String message) {

        public static Warning overpayment(String message) {
            return new Warning("settlement-exceeds-balance", message);
        }
    }
}
