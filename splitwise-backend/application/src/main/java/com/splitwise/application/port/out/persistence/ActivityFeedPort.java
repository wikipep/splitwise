package com.splitwise.application.port.out.persistence;

import com.splitwise.application.common.Page;
import com.splitwise.application.common.PageQuery;
import com.splitwise.application.dto.ActivityEntry;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.user.UserId;

public interface ActivityFeedPort {

    void record(ActivityEntry entry);

    /** Feed dell'utente: tutti i gruppi di cui e' membro, oppure un gruppo specifico. */
    Page<ActivityEntry> findForUser(UserId userId, GroupId groupId, PageQuery page);
}
