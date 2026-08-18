package com.splitwise.application.port.out.system;

import com.splitwise.domain.user.UserId;

import java.util.Optional;

/**
 * Memoria delle richieste di scrittura gia' eseguite.
 * <p>
 * E' il meccanismo che rende sicuro il retry: l'app mobile mette in coda le proprie scritture con
 * una chiave generata sul dispositivo e la riusa a ogni tentativo. Alla seconda richiesta identica
 * il server restituisce la risposta originale invece di creare una seconda spesa.
 */
public interface IdempotencyStore {

    Optional<StoredResponse> find(String key, UserId user, String endpoint);

    void save(String key, UserId user, String endpoint, String requestHash, int status, String body);

    record StoredResponse(String requestHash, int status, String body) {
    }
}
