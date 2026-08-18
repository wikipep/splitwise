package com.splitwise.application.service.expense;

import com.splitwise.application.common.ConcurrencyConflictException;
import com.splitwise.application.common.NotFoundException;
import com.splitwise.application.dto.ActivityEntry;
import com.splitwise.application.dto.ExpenseView;
import com.splitwise.application.port.in.expense.UpdateExpenseUseCase;
import com.splitwise.application.port.out.event.DomainEventPublisher;
import com.splitwise.application.port.out.persistence.ActivityFeedPort;
import com.splitwise.application.port.out.persistence.ExpenseRepository;
import com.splitwise.application.port.out.system.ClockPort;
import com.splitwise.application.port.out.system.IdGenerator;
import com.splitwise.application.port.out.system.TransactionRunner;
import com.splitwise.application.service.support.GroupAccess;
import com.splitwise.application.service.support.ViewMapper;
import com.splitwise.domain.group.Group;
import com.splitwise.domain.ledger.Expense;
import com.splitwise.domain.ledger.ExpenseDraft;
import com.splitwise.domain.ledger.Share;
import com.splitwise.domain.ledger.event.ExpenseEvent;
import com.splitwise.domain.split.SplitCalculator;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Modifica una spesa esistente con controllo di concorrenza ottimistico.
 * <p>
 * Se due persone aprono la stessa spesa e la salvano, la seconda non deve sovrascrivere in
 * silenzio: riceve un conflitto e puo' ricaricare i dati aggiornati.
 */
public class UpdateExpenseService implements UpdateExpenseUseCase {

    private final GroupAccess groupAccess;
    private final ExpenseRepository expenses;
    private final SplitCalculator splitCalculator;
    private final ActivityFeedPort activityFeed;
    private final DomainEventPublisher events;
    private final TransactionRunner transaction;
    private final ViewMapper viewMapper;
    private final IdGenerator ids;
    private final ClockPort clock;

    public UpdateExpenseService(GroupAccess groupAccess, ExpenseRepository expenses,
                                SplitCalculator splitCalculator, ActivityFeedPort activityFeed,
                                DomainEventPublisher events, TransactionRunner transaction,
                                ViewMapper viewMapper, IdGenerator ids, ClockPort clock) {
        this.groupAccess = groupAccess;
        this.expenses = expenses;
        this.splitCalculator = splitCalculator;
        this.activityFeed = activityFeed;
        this.events = events;
        this.transaction = transaction;
        this.viewMapper = viewMapper;
        this.ids = ids;
        this.clock = clock;
    }

    @Override
    public ExpenseView update(Command command) {
        Expense existing = expenses.findById(command.expenseId())
                .orElseThrow(() -> NotFoundException.expense(command.expenseId()));

        Group group = groupAccess.requireMembership(
                existing.groupId().orElseThrow(() -> NotFoundException.expense(command.expenseId())),
                command.actor());

        if (existing.version() != command.expectedVersion()) {
            throw new ConcurrencyConflictException(
                    "La spesa %s e' alla versione %d, la modifica si basa sulla %d"
                            .formatted(existing.id(), existing.version(), command.expectedVersion()));
        }

        Set<UserId> involved = new LinkedHashSet<>();
        command.payers().forEach(p -> involved.add(p.userId()));
        command.split().participants().forEach(p -> involved.add(p.userId()));
        group.requireMembers(involved);

        Instant now = clock.now();
        List<Share> shares = splitCalculator.calculate(command.total(), command.split());
        ExpenseDraft draft = new ExpenseDraft(command.description(), command.notes(), command.total(),
                command.date(), command.category(), command.split().strategy(),
                command.payers(), shares);

        Expense updated = existing.update(draft, command.actor(), now);

        Expense saved = transaction.inTransaction(() -> {
            Expense persisted = expenses.save(updated);
            Map<UserId, User> resolved = viewMapper.resolve(List.of(command.actor()));
            activityFeed.record(new ActivityEntry(ids.newId(), command.actor(),
                    group.id(), "EXPENSE", persisted.id().toString(), "expense.updated",
                    "%s ha modificato \"%s\"".formatted(
                            viewMapper.ref(command.actor(), resolved).name(), persisted.description()),
                    Map.of("expenseId", persisted.id().toString()), now));
            events.publish(new ExpenseEvent.Updated(persisted.id(), group.id(), command.actor(),
                    List.copyOf(persisted.participants()), persisted.description(),
                    persisted.total(), now));
            return persisted;
        });

        return viewMapper.toView(saved);
    }
}
