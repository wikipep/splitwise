package com.splitwise.application.service.expense;

import com.splitwise.application.common.NotFoundException;
import com.splitwise.application.common.Page;
import com.splitwise.application.common.PageQuery;
import com.splitwise.application.dto.ExpenseRevisionView;
import com.splitwise.application.dto.ExpenseView;
import com.splitwise.application.port.in.expense.GetExpenseUseCase;
import com.splitwise.application.port.in.expense.ListGroupExpensesUseCase;
import com.splitwise.application.port.out.persistence.ExpenseFilter;
import com.splitwise.application.port.out.persistence.ExpenseRepository;
import com.splitwise.application.service.support.GroupAccess;
import com.splitwise.application.service.support.ViewMapper;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.Expense;
import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.user.UserId;

import java.util.List;

public class ExpenseQueryService implements GetExpenseUseCase, ListGroupExpensesUseCase {

    private final GroupAccess groupAccess;
    private final ExpenseRepository expenses;
    private final ViewMapper viewMapper;

    public ExpenseQueryService(GroupAccess groupAccess, ExpenseRepository expenses, ViewMapper viewMapper) {
        this.groupAccess = groupAccess;
        this.expenses = expenses;
        this.viewMapper = viewMapper;
    }

    @Override
    public ExpenseView get(UserId actor, ExpenseId expenseId) {
        return viewMapper.toView(load(actor, expenseId));
    }

    @Override
    public List<ExpenseRevisionView> revisions(UserId actor, ExpenseId expenseId) {
        return viewMapper.toRevisionViews(load(actor, expenseId));
    }

    @Override
    public Page<ExpenseView> list(UserId actor, GroupId groupId, ExpenseFilter filter, PageQuery page) {
        groupAccess.requireMembership(groupId, actor);
        return expenses.findByGroup(groupId, filter, page).map(viewMapper::toView);
    }

    private Expense load(UserId actor, ExpenseId expenseId) {
        Expense expense = expenses.findById(expenseId)
                .orElseThrow(() -> NotFoundException.expense(expenseId));
        expense.groupId().ifPresent(groupId -> groupAccess.requireMembership(groupId, actor));
        return expense;
    }
}
