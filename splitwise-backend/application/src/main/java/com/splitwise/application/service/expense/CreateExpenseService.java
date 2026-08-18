package com.splitwise.application.service.expense;

import com.splitwise.application.dto.ActivityEntry;
import com.splitwise.application.dto.ExpenseView;
import com.splitwise.application.port.in.expense.CreateExpenseUseCase;
import com.splitwise.application.port.out.event.DomainEventPublisher;
import com.splitwise.application.port.out.notification.NotificationPort;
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
import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.ledger.Payer;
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
 * Registra una nuova spesa.
 * <p>
 * Sequenza: verifica dell'appartenenza al gruppo, risoluzione delle quote, costruzione
 * dell'aggregato (che valida le proprie invarianti), scrittura ed evento nella stessa
 * transazione, notifica dopo il commit.
 */
public class CreateExpenseService implements CreateExpenseUseCase {

    private final GroupAccess groupAccess;
    private final ExpenseRepository expenses;
    private final SplitCalculator splitCalculator;
    private final ActivityFeedPort activityFeed;
    private final DomainEventPublisher events;
    private final NotificationPort notifications;
    private final TransactionRunner transaction;
    private final ViewMapper viewMapper;
    private final IdGenerator ids;
    private final ClockPort clock;

    public CreateExpenseService(GroupAccess groupAccess, ExpenseRepository expenses,
                                SplitCalculator splitCalculator, ActivityFeedPort activityFeed,
                                DomainEventPublisher events, NotificationPort notifications,
                                TransactionRunner transaction, ViewMapper viewMapper,
                                IdGenerator ids, ClockPort clock) {
        this.groupAccess = groupAccess;
        this.expenses = expenses;
        this.splitCalculator = splitCalculator;
        this.activityFeed = activityFeed;
        this.events = events;
        this.notifications = notifications;
        this.transaction = transaction;
        this.viewMapper = viewMapper;
        this.ids = ids;
        this.clock = clock;
    }

    @Override
    public ExpenseView create(Command command) {
        Group group = groupAccess.requireMembership(command.groupId(), command.actor());
        Instant now = clock.now();

        Set<UserId> involved = new LinkedHashSet<>();
        command.payers().forEach(p -> involved.add(p.userId()));
        command.split().participants().forEach(p -> involved.add(p.userId()));
        group.requireMembers(involved);

        List<Share> shares = splitCalculator.calculate(command.total(), command.split());
        ExpenseDraft draft = new ExpenseDraft(command.description(), command.notes(), command.total(),
                command.date(), command.category(), command.split().strategy(),
                command.payers(), shares);

        Expense expense = Expense.create(ExpenseId.of(ids.newId()), group.id(), draft,
                command.actor(), now);

        Expense saved = transaction.inTransaction(() -> {
            Expense persisted = expenses.save(expense);
            activityFeed.record(activityEntry(persisted, command.actor(), now));
            events.publish(new ExpenseEvent.Created(persisted.id(), group.id(), command.actor(),
                    List.copyOf(persisted.participants()), persisted.description(),
                    persisted.total(), now));
            return persisted;
        });

        notifyParticipants(group, saved, command.actor());
        return viewMapper.toView(saved);
    }

    private ActivityEntry activityEntry(Expense expense, UserId actor, Instant now) {
        Map<UserId, User> resolved = viewMapper.resolve(List.of(actor));
        String actorName = viewMapper.ref(actor, resolved).name();
        return new ActivityEntry(ids.newId(), actor, expense.groupId().orElse(null),
                "EXPENSE", expense.id().toString(), "expense.created",
                "%s ha aggiunto \"%s\" (%s)".formatted(actorName, expense.description(), expense.total()),
                Map.of("expenseId", expense.id().toString()), now);
    }

    private void notifyParticipants(Group group, Expense expense, UserId actor) {
        List<UserId> recipients = expense.participants().stream()
                .filter(participant -> !participant.equals(actor))
                .toList();
        if (recipients.isEmpty()) {
            return;
        }
        Map<UserId, User> resolved = viewMapper.resolve(List.of(actor));
        String actorName = viewMapper.ref(actor, resolved).name();

        notifications.send(new NotificationPort.Notification(recipients,
                "Nuova spesa in " + group.name(),
                "%s ha aggiunto \"%s\" (%s)".formatted(actorName, expense.description(), expense.total()),
                Map.of("groupId", group.id().toString(), "expenseId", expense.id().toString())));
    }
}
