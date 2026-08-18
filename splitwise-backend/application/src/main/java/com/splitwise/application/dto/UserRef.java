package com.splitwise.application.dto;

import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;
import com.splitwise.domain.user.UserStatus;

/**
 * Riferimento leggero a un utente. Le risposte contengono sempre il nome accanto all'id: senza,
 * l'app dovrebbe fare una seconda chiamata solo per scrivere "Marco" al posto di un UUID.
 */
public record UserRef(UserId id, String name, String avatarUrl, boolean ghost) {

    public static UserRef from(User user) {
        return new UserRef(user.id(), user.name(), user.avatarUrl(), user.status() == UserStatus.GHOST);
    }

    /** Ripiego per riferimenti non risolvibili (utente cancellato): la risposta resta valida. */
    public static UserRef unknown(UserId id) {
        return new UserRef(id, "Utente sconosciuto", null, false);
    }
}
