package com.splitwise.adapter.persistence.repository;

import com.splitwise.adapter.persistence.entity.ActivityEventEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ActivityEventJpaRepository extends JpaRepository<ActivityEventEntity, UUID> {

    /** Feed di un gruppo specifico, oppure di tutti i gruppi di cui l'utente e' membro. */
    @Query("""
            select a from ActivityEventEntity a
            where a.groupId in :groupIds
              and (:cursor is null or a.at < :cursor)
            order by a.at desc
            """)
    List<ActivityEventEntity> findFeed(@Param("groupIds") Collection<UUID> groupIds,
                                       @Param("cursor") Instant cursor,
                                       Pageable pageable);
}
