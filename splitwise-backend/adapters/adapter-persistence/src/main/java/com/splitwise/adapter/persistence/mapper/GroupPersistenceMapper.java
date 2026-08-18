package com.splitwise.adapter.persistence.mapper;

import com.splitwise.adapter.persistence.entity.GroupEntity;
import com.splitwise.adapter.persistence.entity.GroupMemberEntity;
import com.splitwise.domain.group.Group;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.group.GroupMember;
import com.splitwise.domain.group.GroupRole;
import com.splitwise.domain.group.GroupType;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.user.UserId;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class GroupPersistenceMapper {

    private GroupPersistenceMapper() {
    }

    public static Group toDomain(GroupEntity entity) {
        List<GroupMember> members = entity.members.stream()
                .map(m -> new GroupMember(UserId.of(m.userId), GroupRole.valueOf(m.role),
                        m.joinedAt, m.leftAt))
                .toList();
        return Group.restore(GroupId.of(entity.id), entity.name, GroupType.valueOf(entity.type),
                CurrencyCode.of(entity.defaultCurrency), entity.simplifyDebts, members,
                UserId.of(entity.createdBy), entity.createdAt);
    }

    /**
     * Riporta l'aggregato sull'entita' aggiornando le righe di appartenenza gia' presenti invece
     * di cancellarle e riscriverle: la cancellazione seguita da reinserimento farebbe scattare
     * l'indice unico sui membri attivi, dato che Hibernate emette gli insert prima dei delete.
     */
    public static GroupEntity toEntity(Group group, GroupEntity existing) {
        GroupEntity entity = existing == null ? new GroupEntity() : existing;
        entity.id = group.id().value();
        entity.name = group.name();
        entity.type = group.type().name();
        entity.defaultCurrency = group.defaultCurrency().code();
        entity.simplifyDebts = group.simplifyDebts();
        entity.createdBy = group.createdBy().value();
        entity.createdAt = group.createdAt();

        List<GroupMemberEntity> updated = new ArrayList<>();
        for (GroupMember member : group.members()) {
            GroupMemberEntity row = findRow(entity, member).orElseGet(() -> {
                GroupMemberEntity created = new GroupMemberEntity();
                created.id = UUID.randomUUID();
                created.group = entity;
                created.userId = member.userId().value();
                created.joinedAt = member.joinedAt();
                return created;
            });
            row.role = member.role().name();
            row.leftAt = member.leftAt();
            updated.add(row);
        }
        entity.members.clear();
        entity.members.addAll(updated);
        return entity;
    }

    private static Optional<GroupMemberEntity> findRow(GroupEntity entity, GroupMember member) {
        return entity.members.stream()
                .filter(row -> row.userId.equals(member.userId().value())
                        && row.joinedAt.equals(member.joinedAt()))
                .findFirst();
    }
}
