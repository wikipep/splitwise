package com.splitwise.adapter.persistence.mapper;

import com.splitwise.adapter.persistence.entity.SettlementEntity;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.Settlement;
import com.splitwise.domain.ledger.SettlementId;
import com.splitwise.domain.ledger.SettlementMethod;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.UserId;

public final class SettlementPersistenceMapper {

    private SettlementPersistenceMapper() {
    }

    public static Settlement toDomain(SettlementEntity entity) {
        return Settlement.restore(SettlementId.of(entity.id),
                entity.groupId == null ? null : GroupId.of(entity.groupId),
                UserId.of(entity.fromUserId), UserId.of(entity.toUserId),
                Money.of(entity.amount, CurrencyCode.of(entity.currency)),
                entity.settledOn, SettlementMethod.valueOf(entity.method), entity.notes,
                UserId.of(entity.createdBy), entity.createdAt, entity.version, entity.deleted);
    }

    public static SettlementEntity toEntity(Settlement settlement, SettlementEntity existing) {
        SettlementEntity entity = existing == null ? new SettlementEntity() : existing;
        entity.id = settlement.id().value();
        entity.groupId = settlement.groupId().map(GroupId::value).orElse(null);
        entity.fromUserId = settlement.fromUserId().value();
        entity.toUserId = settlement.toUserId().value();
        entity.amount = settlement.amount().amount();
        entity.currency = settlement.amount().currency().code();
        entity.settledOn = settlement.settledOn();
        entity.method = settlement.method().name();
        entity.notes = settlement.notes();
        entity.createdBy = settlement.createdBy().value();
        entity.createdAt = settlement.createdAt();
        entity.version = settlement.version();
        entity.deleted = settlement.deleted();
        return entity;
    }
}
