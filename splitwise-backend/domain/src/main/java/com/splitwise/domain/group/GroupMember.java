package com.splitwise.domain.group;

import com.splitwise.domain.user.UserId;

import java.time.Instant;
import java.util.Objects;

/**
 * Appartenenza a un gruppo. L'uscita non cancella la riga ma valorizza {@code leftAt}: le spese
 * storiche continuano a riferirsi a un membro che deve restare risolvibile.
 */
public record GroupMember(UserId userId, GroupRole role, Instant joinedAt, Instant leftAt) {

    public GroupMember {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(joinedAt, "joinedAt");
    }

    public static GroupMember active(UserId userId, GroupRole role, Instant joinedAt) {
        return new GroupMember(userId, role, joinedAt, null);
    }

    public boolean isActive() {
        return leftAt == null;
    }

    public GroupMember leaving(Instant at) {
        return new GroupMember(userId, role, joinedAt, at);
    }
}
