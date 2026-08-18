package com.splitwise.application.port.out.persistence;

import com.splitwise.application.common.Page;
import com.splitwise.application.common.PageQuery;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.Expense;
import com.splitwise.domain.ledger.ExpenseId;

import java.util.Optional;

public interface ExpenseRepository {

    Expense save(Expense expense);

    Optional<Expense> findById(ExpenseId id);

    Page<Expense> findByGroup(GroupId groupId, ExpenseFilter filter, PageQuery page);
}
