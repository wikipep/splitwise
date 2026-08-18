package com.splitwise.adapter.persistence.adapter;

import com.splitwise.adapter.persistence.entity.IdempotencyKeyEntity;
import com.splitwise.adapter.persistence.repository.IdempotencyJpaRepository;
import com.splitwise.application.port.out.system.IdempotencyStore;
import com.splitwise.domain.user.UserId;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Component
public class IdempotencyStoreAdapter implements IdempotencyStore {

    private final IdempotencyJpaRepository repository;

    public IdempotencyStoreAdapter(IdempotencyJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<StoredResponse> find(String key, UserId user, String endpoint) {
        return repository.findById(new IdempotencyKeyEntity.Key(key, user.value()))
                .filter(entity -> entity.endpoint.equals(endpoint))
                .map(entity -> new StoredResponse(entity.requestHash, entity.status, entity.responseBody));
    }

    /**
     * Scrive in una transazione propria: la risposta va registrata anche se la transazione
     * applicativa che l'ha prodotta e' gia' stata chiusa.
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void save(String key, UserId user, String endpoint, String requestHash, int status, String body) {
        IdempotencyKeyEntity entity = new IdempotencyKeyEntity();
        entity.key = new IdempotencyKeyEntity.Key(key, user.value());
        entity.endpoint = endpoint;
        entity.requestHash = requestHash;
        entity.status = status;
        entity.responseBody = body;
        entity.createdAt = Instant.now();
        repository.save(entity);
    }
}
