package com.splitwise.adapter.persistence.repository;

import com.splitwise.adapter.persistence.entity.SettlementEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface SettlementJpaRepository extends JpaRepository<SettlementEntity, UUID> {

    List<SettlementEntity> findByGroupId(UUID groupId);

    @Query("""
            select s from SettlementEntity s
            where s.groupId = :groupId
            order by s.settledOn desc, s.createdAt desc
            """)
    List<SettlementEntity> findPage(@Param("groupId") UUID groupId, Pageable pageable);

    @Query("select s from SettlementEntity s where s.fromUserId = :userId or s.toUserId = :userId")
    List<SettlementEntity> findAllInvolving(@Param("userId") UUID userId);

    @Query("""
            select s from SettlementEntity s
            where (s.fromUserId = :first and s.toUserId = :second)
               or (s.fromUserId = :second and s.toUserId = :first)
            """)
    List<SettlementEntity> findBetween(@Param("first") UUID first, @Param("second") UUID second);
}
