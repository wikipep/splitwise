package com.splitwise.application.service.activity;

import com.splitwise.application.common.Page;
import com.splitwise.application.common.PageQuery;
import com.splitwise.application.dto.ActivityEntry;
import com.splitwise.application.port.in.activity.GetActivityFeedUseCase;
import com.splitwise.application.port.out.persistence.ActivityFeedPort;
import com.splitwise.application.service.support.GroupAccess;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.user.UserId;

public class ActivityService implements GetActivityFeedUseCase {

    private final ActivityFeedPort activityFeed;
    private final GroupAccess groupAccess;

    public ActivityService(ActivityFeedPort activityFeed, GroupAccess groupAccess) {
        this.activityFeed = activityFeed;
        this.groupAccess = groupAccess;
    }

    @Override
    public Page<ActivityEntry> feed(UserId actor, GroupId groupId, PageQuery page) {
        if (groupId != null) {
            groupAccess.requireMembership(groupId, actor);
        }
        return activityFeed.findForUser(actor, groupId, page);
    }
}
