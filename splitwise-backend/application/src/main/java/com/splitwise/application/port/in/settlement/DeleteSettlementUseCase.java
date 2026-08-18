package com.splitwise.application.port.in.settlement;

import com.splitwise.domain.ledger.SettlementId;
import com.splitwise.domain.user.UserId;

public interface DeleteSettlementUseCase {

    void delete(UserId actor, SettlementId settlementId);
}
