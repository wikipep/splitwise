package com.splitwise.application.port.in.balance;

import com.splitwise.application.dto.SimplifiedDebtsView;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.user.UserId;

public interface GetSimplifiedDebtsUseCase {

    SimplifiedDebtsView suggestedSettlements(UserId actor, GroupId groupId);
}
