package com.splitwise.domain.user;

public enum UserStatus {

    /**
     * Utente invitato ma mai autenticato: partecipa alle spese e compare nei saldi, non ha
     * credenziali. Senza questo stato non e' possibile creare un gruppo con amici non registrati,
     * che e' il caso d'uso reale di partenza.
     */
    GHOST,

    ACTIVE,

    DEACTIVATED
}
