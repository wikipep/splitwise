package com.splitwise.application.port.out.security;

import com.splitwise.domain.user.UserId;

/**
 * Verifica del token di accesso.
 * <p>
 * E' una porta separata da {@link TokenIssuer} perche' ha un consumatore diverso: a emettere i
 * token e' il caso d'uso di autenticazione, a verificarli e' il filtro HTTP a ogni richiesta.
 * Tenerle distinte evita che l'adapter REST debba conoscere l'adapter di sicurezza.
 */
public interface AccessTokenVerifier {

    /** @return l'utente a cui appartiene il token; solleva eccezione se non valido o scaduto */
    UserId verifyAccessToken(String accessToken);
}
