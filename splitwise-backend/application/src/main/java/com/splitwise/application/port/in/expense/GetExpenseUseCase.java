package com.splitwise.application.port.in.expense;

import com.splitwise.application.dto.ExpenseRevisionView;
import com.splitwise.application.dto.ExpenseView;
import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.user.UserId;

import java.util.List;

public interface GetExpenseUseCase {

    ExpenseView get(UserId actor, ExpenseId expenseId);

    List<ExpenseRevisionView> revisions(UserId actor, ExpenseId expenseId);
}
