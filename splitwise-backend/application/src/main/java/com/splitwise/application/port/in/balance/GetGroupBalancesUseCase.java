package com.splitwise.application.port.in.balance;

import com.splitwise.application.dto.GroupBalancesView;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.user.UserId;

public interface GetGroupBalancesUseCase {

    GroupBalancesView balances(UserId actor, GroupId groupId);
}
