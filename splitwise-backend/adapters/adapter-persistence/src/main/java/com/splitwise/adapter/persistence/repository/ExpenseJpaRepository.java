package com.splitwise.adapter.persistence.repository;

import com.splitwise.adapter.persistence.entity.ExpenseEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ExpenseJpaRepository extends JpaRepository<ExpenseEntity, UUID> {

    /**
     * Pagina a cursore (<i>keyset</i>) su {@code (expense_date, created_at)} in ordine decrescente.
     * A differenza dell'offset, l'inserimento di una spesa mentre l'utente scorre non fa
     * ricomparire o sparire righe gia' viste.
     */
    @Query("""
            select e from ExpenseEntity e
            where e.groupId = :groupId
              and (:includeDeleted = true or e.deleted = false)
              and (:from is null or e.expenseDate >= :from)
              and (:to is null or e.expenseDate <= :to)
              and (:category is null or e.category = :category)
              and (:participant is null or exists (
                    select 1 from ExpenseSplitEntity s where s.expense = e and s.userId = :participant)
                   or exists (
                    select 1 from ExpensePayerEntity p where p.expense = e and p.userId = :participant))
              and (:cursorDate is null
                   or e.expenseDate < :cursorDate
                   or (e.expenseDate = :cursorDate and e.createdAt < :cursorCreatedAt))
            order by e.expenseDate desc, e.createdAt desc
            """)
    List<ExpenseEntity> findPage(@Param("groupId") UUID groupId,
                                 @Param("includeDeleted") boolean includeDeleted,
                                 @Param("from") LocalDate from,
                                 @Param("to") LocalDate to,
                                 @Param("category") String category,
                                 @Param("participant") UUID participant,
                                 @Param("cursorDate") LocalDate cursorDate,
                                 @Param("cursorCreatedAt") Instant cursorCreatedAt,
                                 Pageable pageable);

    List<ExpenseEntity> findByGroupId(UUID groupId);

    @Query("""
            select distinct e from ExpenseEntity e
            where exists (select 1 from ExpenseSplitEntity s where s.expense = e and s.userId = :userId)
               or exists (select 1 from ExpensePayerEntity p where p.expense = e and p.userId = :userId)
            """)
    List<ExpenseEntity> findAllInvolving(@Param("userId") UUID userId);
}
