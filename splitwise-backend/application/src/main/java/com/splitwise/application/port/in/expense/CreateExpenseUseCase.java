package com.splitwise.application.port.in.expense;

import com.splitwise.application.dto.ExpenseView;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.ExpenseCategory;
import com.splitwise.domain.ledger.Payer;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.split.SplitRequest;
import com.splitwise.domain.user.UserId;

import java.time.LocalDate;
import java.util.List;

/**
 * Registrazione di una spesa: il caso d'uso centrale dell'applicazione.
 * <p>
 * Il comando trasporta l'<i>intento</i> di suddivisione ({@link SplitRequest}), non le quote gia'
 * risolte: gli arrotondamenti li decide il server, in un solo punto.
 */
public interface CreateExpenseUseCase {

    ExpenseView create(Command command);

    record Command(UserId actor,
                   GroupId groupId,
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
