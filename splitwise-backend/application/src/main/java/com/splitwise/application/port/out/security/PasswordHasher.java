package com.splitwise.application.port.out.security;

/** L'algoritmo di hashing e' un dettaglio infrastrutturale: il dominio vede solo una stringa. */
public interface PasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String hash);
}
