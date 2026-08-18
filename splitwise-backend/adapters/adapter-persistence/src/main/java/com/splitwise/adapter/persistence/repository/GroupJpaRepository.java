package com.splitwise.adapter.persistence.repository;

import com.splitwise.adapter.persistence.entity.GroupEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface GroupJpaRepository extends JpaRepository<GroupEntity, UUID> {

    @Query("""
            select distinct g from GroupEntity g
            join g.members m
            where m.userId = :userId and m.leftAt is null
            order by g.createdAt desc
            """)
    List<GroupEntity> findAllByMember(@Param("userId") UUID userId);
}
