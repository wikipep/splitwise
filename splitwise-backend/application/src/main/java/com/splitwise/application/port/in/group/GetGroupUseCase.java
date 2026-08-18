package com.splitwise.application.port.in.group;

import com.splitwise.application.dto.GroupView;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.user.UserId;

import java.util.List;

public interface GetGroupUseCase {

    GroupView get(UserId actor, GroupId groupId);

    List<GroupView> listForUser(UserId actor);
}
