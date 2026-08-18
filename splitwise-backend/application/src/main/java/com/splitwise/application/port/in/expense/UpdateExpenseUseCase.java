package com.splitwise.application.port.in.expense;

import com.splitwise.application.dto.ExpenseView;
import com.splitwise.domain.ledger.ExpenseCategory;
import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.ledger.Payer;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.split.SplitRequest;
import com.splitwise.domain.user.UserId;

import java.time.LocalDate;
import java.util.List;

public interface UpdateExpenseUseCase {

    ExpenseView update(Command command);

    /**
     * @param expectedVersion versione che il client crede di stare modificando; se non coincide
     *                        con quella persistita la modifica viene rifiutata invece di
     *                        sovrascrivere silenziosamente il lavoro di qualcun altro
     */
    record Command(UserId actor,
                   ExpenseId expenseId,
                   long expectedVersion,
                   String description,
                   String notes,
                   Money total,
                   LocalDate date,
                   ExpenseCategory category,
                   List<Payer> payers,
                   SplitRequest split) {

        public Command {
            payers = List.copyOf(payers);
        }
    }
}
