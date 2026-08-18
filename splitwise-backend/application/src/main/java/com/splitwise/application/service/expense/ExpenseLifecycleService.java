package com.splitwise.application.service.expense;

import com.splitwise.application.common.NotFoundException;
import com.splitwise.application.dto.ActivityEntry;
import com.splitwise.application.dto.ExpenseView;
import com.splitwise.application.port.in.expense.DeleteExpenseUseCase;
import com.splitwise.application.port.in.expense.RestoreExpenseUseCase;
import com.splitwise.application.port.out.event.DomainEventPublisher;
import com.splitwise.application.port.out.persistence.ActivityFeedPort;
import com.splitwise.application.port.out.persistence.ExpenseRepository;
import com.splitwise.application.port.out.system.ClockPort;
import com.splitwise.application.port.out.system.IdGenerator;
import com.splitwise.application.port.out.system.TransactionRunner;
import com.splitwise.application.service.support.GroupAccess;
import com.splitwise.application.service.support.ViewMapper;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.Expense;
import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.ledger.event.ExpenseEvent;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Eliminazione e ripristino di una spesa.
 * <p>
 * L'eliminazione e' sempre logica. In un libro mastro condiviso la cancellazione fisica e'
 * inaccettabile: le altre persone devono poter capire perche' il loro saldo e' cambiato.
 */
public class ExpenseLifecycleService implements DeleteExpenseUseCase, RestoreExpenseUseCase {

    private final GroupAccess groupAccess;
    private final ExpenseRepository expenses;
    private final ActivityFeedPort activityFeed;
    private final DomainEventPublisher events;
    private final TransactionRunner transaction;
    private final ViewMapper viewMapper;
    private final IdGenerator ids;
    private final ClockPort clock;

    public ExpenseLifecycleService(GroupAccess groupAccess, ExpenseRepository expenses,
                                   ActivityFeedPort activityFeed, DomainEventPublisher events,
                                   TransactionRunner transaction, ViewMapper viewMapper,
                                   IdGenerator ids, ClockPort clock) {
        this.groupAccess = groupAccess;
        this.expenses = expenses;
        this.activityFeed = activityFeed;
        this.events = events;
        this.transaction = transaction;
        this.viewMapper = viewMapper;
        this.ids = ids;
        this.clock = clock;
    }

    @Override
    public void delete(UserId actor, ExpenseId expenseId) {
        Expense existing = load(expenseId, actor);
        Instant now = clock.now();
        Expense deleted = existing.softDelete(actor, now);

        transaction.inTransaction(() -> {
            Expense persisted = expenses.save(deleted);
            record(persisted, actor, now, "expense.deleted", "ha eliminato");
            events.publish(new ExpenseEvent.Deleted(persisted.id(), persisted.groupId().orElse(null),
                    actor, List.copyOf(persisted.participants()), persisted.description(),
                    persisted.total(), now));
            return persisted;
        });
    }

    @Override
    public ExpenseView restore(UserId actor, ExpenseId expenseId) {
        Expense existing = load(expenseId, actor);
        Instant now = clock.now();
        Expense restored = existing.restoreDeleted(actor, now);

        Expense saved = transaction.inTransaction(() -> {
            Expense persisted = expenses.save(restored);
            record(persisted, actor, now, "expense.restored", "ha ripristinato");
            events.publish(new ExpenseEvent.Restored(persisted.id(), persisted.groupId().orElse(null),
                    actor, List.copyOf(persisted.participants()), persisted.description(),
                    persisted.total(), now));
            return persisted;
        });

        return viewMapper.toView(saved);
    }

    private Expense load(ExpenseId expenseId, UserId actor) {
        Expense existing = expenses.findById(expenseId)
                .orElseThrow(() -> NotFoundException.expense(expenseId));
        GroupId groupId = existing.groupId()
                .orElseThrow(() -> NotFoundException.expense(expenseId));
        groupAccess.requireMembership(groupId, actor);
        return existing;
    }

    private void record(Expense expense, UserId actor, Instant now, String type, String verb) {
        Map<UserId, User> resolved = viewMapper.resolve(List.of(actor));
        activityFeed.record(new ActivityEntry(ids.newId(), actor, expense.groupId().orElse(null),
                "EXPENSE", expense.id().toString(), type,
                "%s %s \"%s\"".formatted(viewMapper.ref(actor, resolved).name(), verb, expense.description()),
                Map.of("expenseId", expense.id().toString()), now));
    }
}
