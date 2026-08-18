package com.splitwise.adapter.persistence.repository;

import com.splitwise.adapter.persistence.entity.OutboxEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OutboxJpaRepository extends JpaRepository<OutboxEventEntity, Long> {

    List<OutboxEventEntity> findTop100ByPublishedAtIsNullOrderByIdAsc();
}
