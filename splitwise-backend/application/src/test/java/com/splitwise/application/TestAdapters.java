package com.splitwise.application;

import com.splitwise.application.common.Page;
import com.splitwise.application.common.PageQuery;
import com.splitwise.application.dto.ActivityEntry;
import com.splitwise.application.port.out.event.DomainEventPublisher;
import com.splitwise.application.port.out.notification.NotificationPort;
import com.splitwise.application.port.out.persistence.ActivityFeedPort;
import com.splitwise.application.port.out.persistence.ExpenseFilter;
import com.splitwise.application.port.out.persistence.ExpenseRepository;
import com.splitwise.application.port.out.persistence.GroupRepository;
import com.splitwise.application.port.out.persistence.LedgerQueryPort;
import com.splitwise.application.port.out.persistence.SettlementRepository;
import com.splitwise.application.port.out.persistence.UserRepository;
import com.splitwise.application.port.out.security.PasswordHasher;
import com.splitwise.application.port.out.system.ClockPort;
import com.splitwise.application.port.out.system.IdGenerator;
import com.splitwise.application.port.out.system.TransactionRunner;
import com.splitwise.domain.group.Group;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.Expense;
import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.ledger.LedgerEntry;
import com.splitwise.domain.ledger.Settlement;
import com.splitwise.domain.ledger.SettlementId;
import com.splitwise.domain.shared.DomainEvent;
import com.splitwise.domain.user.Email;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Implementazioni in memoria delle porte di uscita.
 * <p>
 * Esistono per dimostrare, oltre che per testare: i casi d'uso girano per intero senza database,
 * senza Spring e senza HTTP. Se un giorno smettessero di funzionare cosi', vorrebbe dire che una
 * dipendenza infrastrutturale e' rientrata dalla finestra.
 */
public final class TestAdapters {

    private TestAdapters() {
    }

    public static final class InMemoryUsers implements UserRepository {
        private final Map<UserId, User> store = new LinkedHashMap<>();

        @Override
        public User save(User user) {
            store.put(user.id(), user);
            return user;
        }

        @Override
        public Optional<User> findById(UserId id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public Optional<User> findByEmail(Email email) {
            return store.values().stream().filter(u -> u.email().equals(email)).findFirst();
        }

        @Override
        public Map<UserId, User> findAllByIds(Collection<UserId> ids) {
            Map<UserId, User> result = new LinkedHashMap<>();
            ids.forEach(id -> Optional.ofNullable(store.get(id)).ifPresent(u -> result.put(id, u)));
            return result;
        }

        @Override
        public List<User> findAllByIdsOrdered(List<UserId> ids) {
            return ids.stream().map(store::get).filter(java.util.Objects::nonNull).toList();
        }
    }

    public static final class InMemoryGroups implements GroupRepository {
        private final Map<GroupId, Group> store = new LinkedHashMap<>();

        @Override
        public Group save(Group group) {
            store.put(group.id(), group);
            return group;
        }

        @Override
        public Optional<Group> findById(GroupId id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public List<Group> findAllByMember(UserId userId) {
            return store.values().stream().filter(g -> g.isMember(userId)).toList();
        }
    }

    public static final class InMemoryExpenses implements ExpenseRepository {
        final Map<ExpenseId, Expense> store = new LinkedHashMap<>();

        @Override
        public Expense save(Expense expense) {
            store.put(expense.id(), expense);
            return expense;
        }

        @Override
        public Optional<Expense> findById(ExpenseId id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public Page<Expense> findByGroup(GroupId groupId, ExpenseFilter filter, PageQuery page) {
            List<Expense> items = store.values().stream()
                    .filter(e -> e.groupId().map(groupId::equals).orElse(false))
                    .filter(e -> filter.includeDeleted() || !e.deleted())
                    .limit(page.limit())
                    .toList();
            return Page.of(items, null);
        }
    }

    public static final class InMemorySettlements implements SettlementRepository {
        final Map<SettlementId, Settlement> store = new LinkedHashMap<>();

        @Override
        public Settlement save(Settlement settlement) {
            store.put(settlement.id(), settlement);
            return settlement;
        }

        @Override
        public Optional<Settlement> findById(SettlementId id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public Page<Settlement> findByGroup(GroupId groupId, PageQuery page) {
            return Page.of(store.values().stream()
                    .filter(s -> s.groupId().map(groupId::equals).orElse(false))
                    .toList(), null);
        }
    }

    public static final class InMemoryLedger implements LedgerQueryPort {
        private final InMemoryExpenses expenses;
        private final InMemorySettlements settlements;

        public InMemoryLedger(InMemoryExpenses expenses, InMemorySettlements settlements) {
            this.expenses = expenses;
            this.settlements = settlements;
        }

        private List<LedgerEntry> all() {
            List<LedgerEntry> entries = new ArrayList<>(expenses.store.values());
            entries.addAll(settlements.store.values());
            return entries;
        }

        @Override
        public List<LedgerEntry> entriesForGroup(GroupId groupId) {
            return all().stream()
                    .filter(e -> e.groupId().map(groupId::equals).orElse(false))
                    .toList();
        }

        @Override
        public List<LedgerEntry> entriesForUser(UserId userId) {
            return all().stream()
                    .filter(e -> e.netEffects().containsKey(userId))
                    .toList();
        }

        @Override
        public List<LedgerEntry> entriesBetween(UserId first, UserId second) {
            return all().stream()
                    .filter(e -> e.netEffects().containsKey(first) && e.netEffects().containsKey(second))
                    .toList();
        }
    }

    public static final class RecordingActivityFeed implements ActivityFeedPort {
        public final List<ActivityEntry> entries = new ArrayList<>();

        @Override
        public void record(ActivityEntry entry) {
            entries.add(entry);
        }

        @Override
        public Page<ActivityEntry> findForUser(UserId userId, GroupId groupId, PageQuery page) {
            return Page.of(entries.stream()
                    .filter(e -> groupId == null || groupId.equals(e.groupId()))
                    .toList(), null);
        }
    }

    public static final class RecordingEvents implements DomainEventPublisher {
        public final List<DomainEvent> published = new ArrayList<>();

        @Override
        public void publish(DomainEvent event) {
            published.add(event);
        }
    }

    public static final class RecordingNotifications implements NotificationPort {
        public final List<Notification> sent = new ArrayList<>();

        @Override
        public void send(Notification notification) {
            sent.add(notification);
        }
    }

    /** Esegue il lavoro senza transazione reale: il confine resta comunque esplicito nel codice. */
    public static final class DirectTransactionRunner implements TransactionRunner {
        @Override
        public <T> T inTransaction(Supplier<T> work) {
            return work.get();
        }
    }

    public static final class FixedClock implements ClockPort {
        private Instant now;

        public FixedClock(Instant now) {
            this.now = now;
        }

        public void advance(long seconds) {
            now = now.plusSeconds(seconds);
        }

        @Override
        public Instant now() {
            return now;
        }

        @Override
        public LocalDate today() {
            return LocalDate.ofInstant(now, ZoneOffset.UTC);
        }
    }

    /** Identificativi prevedibili: i test falliscono in modo riproducibile. */
    public static final class SequentialIds implements IdGenerator {
        private final AtomicLong counter = new AtomicLong();

        @Override
        public UUID newId() {
            return new UUID(0xC0FFEEL, counter.incrementAndGet());
        }
    }

    public static final class PlainTextHasher implements PasswordHasher {
        @Override
        public String hash(String rawPassword) {
            return "hashed:" + rawPassword;
        }

        @Override
        public boolean matches(String rawPassword, String hash) {
            return hash.equals(hash(rawPassword));
        }
    }
}
