package com.splitwise.application.port.in.settlement;

import com.splitwise.application.dto.RecordSettlementResult;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.SettlementMethod;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.UserId;

import java.time.LocalDate;

public interface RecordSettlementUseCase {

    RecordSettlementResult record(Command command);

    record Command(UserId actor,
                   GroupId groupId,
                   UserId fromUserId,
                   UserId toUserId,
                   Money amount,
                   LocalDate settledOn,
                   SettlementMethod method,
                   String notes) {
    }
}
