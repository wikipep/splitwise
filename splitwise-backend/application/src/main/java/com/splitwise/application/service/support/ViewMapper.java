package com.splitwise.application.service.support;

import com.splitwise.application.dto.ExpenseRevisionView;
import com.splitwise.application.dto.ExpenseView;
import com.splitwise.application.dto.SettlementView;
import com.splitwise.application.dto.UserRef;
import com.splitwise.application.port.out.persistence.UserRepository;
import com.splitwise.domain.ledger.Expense;
import com.splitwise.domain.ledger.Settlement;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Traduce gli aggregati in viste applicative, risolvendo in blocco i nomi degli utenti.
 * <p>
 * La risoluzione in blocco esiste per un motivo pratico: una spesa con otto partecipanti non deve
 * costare otto query solo per scrivere gli otto nomi.
 */
public class ViewMapper {

    private final UserRepository users;

    public ViewMapper(UserRepository users) {
        this.users = users;
    }

    public ExpenseView toView(Expense expense) {
        Set<UserId> ids = new LinkedHashSet<>(expense.participants());
        ids.add(expense.createdBy());
        Map<UserId, User> resolved = users.findAllByIds(ids);

        List<ExpenseView.PayerView> payers = expense.payers().stream()
                .map(p -> new ExpenseView.PayerView(ref(p.userId(), resolved), p.amount()))
                .toList();
        List<ExpenseView.ShareView> splits = expense.splits().stream()
                .map(s -> new ExpenseView.ShareView(ref(s.userId(), resolved), s.owed(), s.input()))
                .toList();
        List<ExpenseView.AmountView> netEffect = expense.netEffects().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> new ExpenseView.AmountView(ref(e.getKey(), resolved), e.getValue()))
                .toList();

        return new ExpenseView(
                expense.id(),
                expense.groupId().orElse(null),
                expense.description(),
                expense.notes(),
                expense.total(),
                expense.date(),
                expense.category(),
                expense.splitStrategy(),
                payers,
                splits,
                netEffect,
                expense.version(),
                ref(expense.createdBy(), resolved),
                expense.createdAt(),
                expense.updatedAt(),
                expense.deleted());
    }

    public List<ExpenseRevisionView> toRevisionViews(Expense expense) {
        Set<UserId> actors = expense.revisions().stream()
                .map(r -> r.actor())
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        Map<UserId, User> resolved = users.findAllByIds(actors);

        return expense.revisions().stream()
                .sorted(Comparator.comparingInt(r -> r.revisionNo()))
                .map(r -> new ExpenseRevisionView(r.revisionNo(), r.type(), ref(r.actor(), resolved),
                        r.at(), r.changes()))
                .toList();
    }

    public SettlementView toView(Settlement settlement) {
        Map<UserId, User> resolved =
                users.findAllByIds(List.of(settlement.fromUserId(), settlement.toUserId()));
        return new SettlementView(
                settlement.id(),
                settlement.groupId().orElse(null),
                ref(settlement.fromUserId(), resolved),
                ref(settlement.toUserId(), resolved),
                settlement.amount(),
                settlement.settledOn(),
                settlement.method(),
                settlement.notes(),
                settlement.createdAt(),
                settlement.deleted());
    }

    public Map<UserId, User> resolve(Collection<UserId> ids) {
        return users.findAllByIds(ids);
    }

    public UserRef ref(UserId id, Map<UserId, User> resolved) {
        User user = resolved.get(id);
        return user == null ? UserRef.unknown(id) : UserRef.from(user);
    }

    /** Formattazione condivisa per i testi di activity feed e notifiche. */
    public static String format(Money money) {
        return money.toString();
    }
}
