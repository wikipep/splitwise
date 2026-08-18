package com.splitwise.adapter.persistence.adapter;

import com.splitwise.adapter.persistence.entity.ExpenseEntity;
import com.splitwise.adapter.persistence.mapper.ExpensePersistenceMapper;
import com.splitwise.adapter.persistence.repository.ExpenseJpaRepository;
import com.splitwise.application.common.Page;
import com.splitwise.application.common.PageQuery;
import com.splitwise.application.port.out.persistence.ExpenseFilter;
import com.splitwise.application.port.out.persistence.ExpenseRepository;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.Expense;
import com.splitwise.domain.ledger.ExpenseId;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Component
public class ExpensePersistenceAdapter implements ExpenseRepository {

    private final ExpenseJpaRepository repository;
    private final ExpensePersistenceMapper mapper;

    public ExpensePersistenceAdapter(ExpenseJpaRepository repository, ExpensePersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public Expense save(Expense expense) {
        ExpenseEntity existing = repository.findById(expense.id().value()).orElse(null);
        ExpenseEntity entity = repository.save(mapper.toEntity(expense, existing));
        return mapper.toDomain(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Expense> findById(ExpenseId id) {
        return repository.findById(id.value()).map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Expense> findByGroup(GroupId groupId, ExpenseFilter filter, PageQuery page) {
        Cursors.Position position = Cursors.decode(page.cursor());

        // Si chiede un elemento in piu' del necessario: se arriva, esiste una pagina successiva.
        List<ExpenseEntity> rows = repository.findPage(
                groupId.value(),
                filter.includeDeleted(),
                filter.from(),
                filter.to(),
                filter.category() == null ? null : filter.category().name(),
                filter.participant() == null ? null : filter.participant().value(),
                position.date(),
                position.createdAt(),
                PageRequest.of(0, page.limit() + 1));

        boolean hasMore = rows.size() > page.limit();
        List<ExpenseEntity> pageRows = hasMore ? rows.subList(0, page.limit()) : rows;

        String nextCursor = null;
        if (hasMore) {
            ExpenseEntity last = pageRows.getLast();
            nextCursor = Cursors.encode(last.expenseDate, last.createdAt);
        }

        return Page.of(pageRows.stream().map(mapper::toDomain).toList(), nextCursor);
    }
}
