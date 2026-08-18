package com.splitwise.application.port.out.persistence;

import com.splitwise.domain.group.Group;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.user.UserId;

import java.util.List;
import java.util.Optional;

public interface GroupRepository {

    Group save(Group group);

    Optional<Group> findById(GroupId id);

    List<Group> findAllByMember(UserId userId);
}
