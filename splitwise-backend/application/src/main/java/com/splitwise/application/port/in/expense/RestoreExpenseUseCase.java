package com.splitwise.application.port.in.expense;

import com.splitwise.application.dto.ExpenseView;
import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.user.UserId;

public interface RestoreExpenseUseCase {

    ExpenseView restore(UserId actor, ExpenseId expenseId);
}
