package com.splitwise.domain.group.event;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.shared.DomainEvent;
import com.splitwise.domain.user.UserId;

import java.time.Instant;

public sealed interface GroupEvent extends DomainEvent {

    GroupId groupId();

    UserId actor();

    @Override
    default String aggregateId() {
        return groupId().toString();
    }

    record Created(GroupId groupId, UserId actor, String name, Instant occurredAt) implements GroupEvent {
        @Override
        public String type() {
            return "group.created";
        }
    }

    record MemberAdded(GroupId groupId, UserId actor, UserId member, Instant occurredAt) implements GroupEvent {
        @Override
        public String type() {
            return "group.member_added";
        }
    }

    record MemberRemoved(GroupId groupId, UserId actor, UserId member, Instant occurredAt) implements GroupEvent {
        @Override
        public String type() {
            return "group.member_removed";
        }
    }
}
