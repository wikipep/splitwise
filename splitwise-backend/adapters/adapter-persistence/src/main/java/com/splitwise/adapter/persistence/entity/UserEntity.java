package com.splitwise.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Entita' di persistenza dell'utente.
 * <p>
 * Le entita' di questo package sono strutture dati interne all'adapter, non modello di dominio:
 * per questo hanno campi pubblici e nessun comportamento. Il modello ricco vive in
 * {@code com.splitwise.domain}, e il passaggio fra i due mondi e' esplicito nei mapper.
 */
@Entity
@Table(name = "users")
public class UserEntity {

    @Id
    public UUID id;

    @Column(nullable = false)
    public String name;

    @Column(nullable = false, unique = true)
    public String email;

    @Column(nullable = false)
    public String status;

    @Column(name = "default_currency", nullable = false, length = 3)
    public String defaultCurrency;

    @Column(name = "password_hash")
    public String passwordHash;

    @Column(name = "avatar_url")
    public String avatarUrl;

    public String locale;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt;
}
