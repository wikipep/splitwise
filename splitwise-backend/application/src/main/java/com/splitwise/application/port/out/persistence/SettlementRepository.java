package com.splitwise.application.port.out.persistence;

import com.splitwise.application.common.Page;
import com.splitwise.application.common.PageQuery;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.Settlement;
import com.splitwise.domain.ledger.SettlementId;

import java.util.Optional;

public interface SettlementRepository {

    Settlement save(Settlement settlement);

    Optional<Settlement> findById(SettlementId id);

    Page<Settlement> findByGroup(GroupId groupId, PageQuery page);
}
