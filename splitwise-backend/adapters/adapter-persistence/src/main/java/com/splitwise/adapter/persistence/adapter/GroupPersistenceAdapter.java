package com.splitwise.adapter.persistence.adapter;

import com.splitwise.adapter.persistence.entity.GroupEntity;
import com.splitwise.adapter.persistence.mapper.GroupPersistenceMapper;
import com.splitwise.adapter.persistence.repository.GroupJpaRepository;
import com.splitwise.application.port.out.persistence.GroupRepository;
import com.splitwise.domain.group.Group;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.user.UserId;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Component
public class GroupPersistenceAdapter implements GroupRepository {

    private final GroupJpaRepository repository;

    public GroupPersistenceAdapter(GroupJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public Group save(Group group) {
        GroupEntity existing = repository.findById(group.id().value()).orElse(null);
        return GroupPersistenceMapper.toDomain(
                repository.save(GroupPersistenceMapper.toEntity(group, existing)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Group> findById(GroupId id) {
        return repository.findById(id.value()).map(GroupPersistenceMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Group> findAllByMember(UserId userId) {
        return repository.findAllByMember(userId.value()).stream()
                .map(GroupPersistenceMapper::toDomain)
                .toList();
    }
}
