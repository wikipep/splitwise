package com.splitwise.domain.ledger.event;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.shared.DomainEvent;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.UserId;

import java.time.Instant;
import java.util.List;

/** Eventi del ciclo di vita di una spesa. Alimentano activity feed e notifiche. */
public sealed interface ExpenseEvent extends DomainEvent {

    ExpenseId expenseId();

    GroupId groupId();

    UserId actor();

    List<UserId> participants();

    @Override
    default String aggregateId() {
        return expenseId().toString();
    }

    record Created(ExpenseId expenseId, GroupId groupId, UserId actor, List<UserId> participants,
                   String description, Money total, Instant occurredAt) implements ExpenseEvent {
        @Override
        public String type() {
            return "expense.created";
        }
    }

    record Updated(ExpenseId expenseId, GroupId groupId, UserId actor, List<UserId> participants,
                   String description, Money total, Instant occurredAt) implements ExpenseEvent {
        @Override
        public String type() {
            return "expense.updated";
        }
    }

    record Deleted(ExpenseId expenseId, GroupId groupId, UserId actor, List<UserId> participants,
                   String description, Money total, Instant occurredAt) implements ExpenseEvent {
        @Override
        public String type() {
            return "expense.deleted";
        }
    }

    record Restored(ExpenseId expenseId, GroupId groupId, UserId actor, List<UserId> participants,
                    String description, Money total, Instant occurredAt) implements ExpenseEvent {
        @Override
        public String type() {
            return "expense.restored";
        }
    }
}
