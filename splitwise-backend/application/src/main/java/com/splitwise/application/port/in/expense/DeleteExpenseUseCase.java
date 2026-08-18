package com.splitwise.application.port.in.expense;

import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.user.UserId;

/** Eliminazione logica: la spesa esce dai saldi ma resta ripristinabile e tracciata. */
public interface DeleteExpenseUseCase {

    void delete(UserId actor, ExpenseId expenseId);
}
