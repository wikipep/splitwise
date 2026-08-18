package com.splitwise.application.port.in.activity;

import com.splitwise.application.common.Page;
import com.splitwise.application.common.PageQuery;
import com.splitwise.application.dto.ActivityEntry;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.user.UserId;

public interface GetActivityFeedUseCase {

    Page<ActivityEntry> feed(UserId actor, GroupId groupId, PageQuery page);
}
