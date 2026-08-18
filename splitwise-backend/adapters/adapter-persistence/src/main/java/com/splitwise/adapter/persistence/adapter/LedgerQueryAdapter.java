package com.splitwise.adapter.persistence.adapter;

import com.splitwise.adapter.persistence.mapper.ExpensePersistenceMapper;
import com.splitwise.adapter.persistence.mapper.SettlementPersistenceMapper;
import com.splitwise.adapter.persistence.repository.ExpenseJpaRepository;
import com.splitwise.adapter.persistence.repository.SettlementJpaRepository;
import com.splitwise.application.port.out.persistence.LedgerQueryPort;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.LedgerEntry;
import com.splitwise.domain.user.UserId;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Lettura dei movimenti per il calcolo dei saldi.
 * <p>
 * Oggi carica gli aggregati e lascia fare i conti al dominio: e' la soluzione piu' semplice e,
 * soprattutto, quella che non puo' divergere dal ledger. Quando i volumi lo richiederanno, e'
 * questa classe - e solo questa - a doversi trasformare in una query aggregata o in una
 * proiezione materializzata: la porta e i casi d'uso restano identici.
 */
@Component
public class LedgerQueryAdapter implements LedgerQueryPort {

    private final ExpenseJpaRepository expenses;
    private final SettlementJpaRepository settlements;
    private final ExpensePersistenceMapper expenseMapper;

    public LedgerQueryAdapter(ExpenseJpaRepository expenses, SettlementJpaRepository settlements,
                              ExpensePersistenceMapper expenseMapper) {
        this.expenses = expenses;
        this.settlements = settlements;
        this.expenseMapper = expenseMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerEntry> entriesForGroup(GroupId groupId) {
        List<LedgerEntry> entries = new ArrayList<>();
        expenses.findByGroupId(groupId.value()).forEach(e -> entries.add(expenseMapper.toDomain(e)));
        settlements.findByGroupId(groupId.value())
                .forEach(s -> entries.add(SettlementPersistenceMapper.toDomain(s)));
        return entries;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerEntry> entriesForUser(UserId userId) {
        List<LedgerEntry> entries = new ArrayList<>();
        expenses.findAllInvolving(userId.value()).forEach(e -> entries.add(expenseMapper.toDomain(e)));
        settlements.findAllInvolving(userId.value())
                .forEach(s -> entries.add(SettlementPersistenceMapper.toDomain(s)));
        return entries;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerEntry> entriesBetween(UserId first, UserId second) {
        List<LedgerEntry> entries = new ArrayList<>();
        expenses.findAllInvolving(first.value()).stream()
                .map(expenseMapper::toDomain)
                .filter(expense -> expense.participants().contains(second))
                .forEach(entries::add);
        settlements.findBetween(first.value(), second.value())
                .forEach(s -> entries.add(SettlementPersistenceMapper.toDomain(s)));
        return entries;
    }
}
