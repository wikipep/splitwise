package com.splitwise.adapter.persistence.adapter;

import com.splitwise.adapter.persistence.entity.SettlementEntity;
import com.splitwise.adapter.persistence.mapper.SettlementPersistenceMapper;
import com.splitwise.adapter.persistence.repository.SettlementJpaRepository;
import com.splitwise.application.common.Page;
import com.splitwise.application.common.PageQuery;
import com.splitwise.application.port.out.persistence.SettlementRepository;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.Settlement;
import com.splitwise.domain.ledger.SettlementId;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
public class SettlementPersistenceAdapter implements SettlementRepository {

    private final SettlementJpaRepository repository;

    public SettlementPersistenceAdapter(SettlementJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public Settlement save(Settlement settlement) {
        SettlementEntity existing = repository.findById(settlement.id().value()).orElse(null);
        return SettlementPersistenceMapper.toDomain(
                repository.save(SettlementPersistenceMapper.toEntity(settlement, existing)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Settlement> findById(SettlementId id) {
        return repository.findById(id.value()).map(SettlementPersistenceMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Settlement> findByGroup(GroupId groupId, PageQuery page) {
        return Page.of(repository.findPage(groupId.value(), PageRequest.of(0, page.limit())).stream()
                .map(SettlementPersistenceMapper::toDomain)
                .toList(), null);
    }
}
