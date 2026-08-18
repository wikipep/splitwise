package com.splitwise.application.dto;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.group.GroupRole;
import com.splitwise.domain.group.GroupType;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;

import java.time.Instant;
import java.util.List;

public record GroupView(GroupId id,
                        String name,
                        GroupType type,
                        CurrencyCode defaultCurrency,
                        boolean simplifyDebts,
                        List<MemberView> members,
                        List<Money> viewerBalance,
                        Instant createdAt) {

    public record MemberView(UserRef user, GroupRole role, Instant joinedAt) {
    }
}
