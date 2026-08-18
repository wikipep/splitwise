package com.splitwise.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "idempotency_keys")
public class IdempotencyKeyEntity {

    @EmbeddedId
    public Key key;

    @Column(nullable = false)
    public String endpoint;

    @Column(name = "request_hash", nullable = false)
    public String requestHash;

    @Column(nullable = false)
    public int status;

    @Column(name = "response_body", columnDefinition = "text")
    public String responseBody;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt;

    @Embeddable
    public static class Key implements Serializable {

        @Column(name = "idempotency_key", nullable = false)
        public String idempotencyKey;

        @Column(name = "user_id", nullable = false)
        public UUID userId;

        public Key() {
        }

        public Key(String idempotencyKey, UUID userId) {
            this.idempotencyKey = idempotencyKey;
            this.userId = userId;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key other
                    && Objects.equals(idempotencyKey, other.idempotencyKey)
                    && Objects.equals(userId, other.userId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(idempotencyKey, userId);
        }
    }
}
