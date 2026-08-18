package com.splitwise.adapter.persistence.adapter;

import com.splitwise.adapter.persistence.entity.UserEntity;
import com.splitwise.adapter.persistence.mapper.UserPersistenceMapper;
import com.splitwise.adapter.persistence.repository.UserJpaRepository;
import com.splitwise.application.port.out.persistence.UserRepository;
import com.splitwise.domain.user.Email;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
public class UserPersistenceAdapter implements UserRepository {

    private final UserJpaRepository repository;

    public UserPersistenceAdapter(UserJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public User save(User user) {
        UserEntity existing = repository.findById(user.id().value()).orElse(null);
        return UserPersistenceMapper.toDomain(repository.save(UserPersistenceMapper.toEntity(user, existing)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findById(UserId id) {
        return repository.findById(id.value()).map(UserPersistenceMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findByEmail(Email email) {
        return repository.findByEmail(email.value()).map(UserPersistenceMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UserId, User> findAllByIds(Collection<UserId> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<UUID> raw = ids.stream().map(UserId::value).toList();
        Map<UserId, User> result = new LinkedHashMap<>();
        repository.findByIdIn(raw).forEach(entity -> {
            User user = UserPersistenceMapper.toDomain(entity);
            result.put(user.id(), user);
        });
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<User> findAllByIdsOrdered(List<UserId> ids) {
        Map<UserId, User> resolved = findAllByIds(ids);
        return ids.stream().map(resolved::get).filter(java.util.Objects::nonNull).toList();
    }
}
