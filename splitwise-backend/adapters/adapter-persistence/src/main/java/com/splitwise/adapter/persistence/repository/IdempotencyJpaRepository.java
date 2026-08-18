package com.splitwise.adapter.persistence.repository;

import com.splitwise.adapter.persistence.entity.IdempotencyKeyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdempotencyJpaRepository
        extends JpaRepository<IdempotencyKeyEntity, IdempotencyKeyEntity.Key> {
}
