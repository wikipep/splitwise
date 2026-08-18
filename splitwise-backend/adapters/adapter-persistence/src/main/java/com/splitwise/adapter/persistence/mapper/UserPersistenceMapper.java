package com.splitwise.adapter.persistence.mapper;

import com.splitwise.adapter.persistence.entity.UserEntity;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.user.Email;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;
import com.splitwise.domain.user.UserStatus;

public final class UserPersistenceMapper {

    private UserPersistenceMapper() {
    }

    public static User toDomain(UserEntity entity) {
        return User.restore(UserId.of(entity.id), entity.name, Email.of(entity.email),
                UserStatus.valueOf(entity.status), CurrencyCode.of(entity.defaultCurrency),
                entity.passwordHash, entity.avatarUrl, entity.locale, entity.createdAt);
    }

    public static UserEntity toEntity(User user, UserEntity existing) {
        UserEntity entity = existing == null ? new UserEntity() : existing;
        entity.id = user.id().value();
        entity.name = user.name();
        entity.email = user.email().value();
        entity.status = user.status().name();
        entity.defaultCurrency = user.defaultCurrency().code();
        entity.passwordHash = user.passwordHash().orElse(null);
        entity.avatarUrl = user.avatarUrl();
        entity.locale = user.locale();
        entity.createdAt = user.createdAt();
        return entity;
    }
}
