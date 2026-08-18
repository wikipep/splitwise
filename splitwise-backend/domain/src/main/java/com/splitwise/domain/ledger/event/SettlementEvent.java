package com.splitwise.domain.ledger.event;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.SettlementId;
import com.splitwise.domain.shared.DomainEvent;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.UserId;

import java.time.Instant;

public sealed interface SettlementEvent extends DomainEvent {

    SettlementId settlementId();

    @Override
    default String aggregateId() {
        return settlementId().toString();
    }

    record Recorded(SettlementId settlementId, GroupId groupId, UserId actor, UserId fromUserId,
                    UserId toUserId, Money amount, Instant occurredAt) implements SettlementEvent {
        @Override
        public String type() {
            return "settlement.recorded";
        }
    }

    record Deleted(SettlementId settlementId, GroupId groupId, UserId actor, UserId fromUserId,
                   UserId toUserId, Money amount, Instant occurredAt) implements SettlementEvent {
        @Override
        public String type() {
            return "settlement.deleted";
        }
    }
}
