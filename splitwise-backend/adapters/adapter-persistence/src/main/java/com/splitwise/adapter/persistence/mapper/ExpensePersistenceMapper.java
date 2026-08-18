package com.splitwise.adapter.persistence.mapper;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.splitwise.adapter.persistence.entity.ExpenseEntity;
import com.splitwise.adapter.persistence.entity.ExpensePayerEntity;
import com.splitwise.adapter.persistence.entity.ExpenseRevisionEntity;
import com.splitwise.adapter.persistence.entity.ExpenseSplitEntity;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.Expense;
import com.splitwise.domain.ledger.ExpenseCategory;
import com.splitwise.domain.ledger.ExpenseDraft;
import com.splitwise.domain.ledger.ExpenseId;
import com.splitwise.domain.ledger.ExpenseRevision;
import com.splitwise.domain.ledger.FieldChange;
import com.splitwise.domain.ledger.Payer;
import com.splitwise.domain.ledger.Share;
import com.splitwise.domain.ledger.ShareInput;
import com.splitwise.domain.ledger.SplitStrategy;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.user.UserId;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Conversione fra l'aggregato {@link Expense} e le sue righe di database.
 * <p>
 * E' volutamente scritto a mano. Un mapper automatico su un aggregato con invarianti forti
 * nasconderebbe proprio i punti in cui il modello relazionale e quello di dominio divergono.
 */
public class ExpensePersistenceMapper {

    private static final TypeReference<List<FieldChange>> CHANGES_TYPE = new TypeReference<>() {
    };

    private final ObjectMapper objectMapper;

    public ExpensePersistenceMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Expense toDomain(ExpenseEntity entity) {
        CurrencyCode currency = CurrencyCode.of(entity.currency);

        List<Payer> payers = entity.payers.stream()
                .sorted(Comparator.comparing(p -> p.userId))
                .map(p -> Payer.of(UserId.of(p.userId), Money.of(p.amount, CurrencyCode.of(p.currency))))
                .toList();

        List<Share> splits = entity.splits.stream()
                .sorted(Comparator.comparing(s -> s.userId))
                .map(s -> Share.of(UserId.of(s.userId),
                        Money.of(s.amount, CurrencyCode.of(s.currency)),
                        new ShareInput(SplitStrategy.valueOf(s.inputKind), s.inputValue)))
                .toList();

        List<ExpenseRevision> revisions = entity.revisions.stream()
                .sorted(Comparator.comparingInt(r -> r.revisionNo))
                .map(r -> new ExpenseRevision(r.revisionNo,
                        ExpenseRevision.RevisionType.valueOf(r.type), UserId.of(r.actorId), r.at,
                        readChanges(r.changes)))
                .toList();

        ExpenseDraft draft = new ExpenseDraft(entity.description, entity.notes,
                Money.of(entity.totalAmount, currency), entity.expenseDate,
                ExpenseCategory.valueOf(entity.category), SplitStrategy.valueOf(entity.splitStrategy),
                payers, splits);

        return Expense.restore(ExpenseId.of(entity.id),
                entity.groupId == null ? null : GroupId.of(entity.groupId),
                draft, UserId.of(entity.createdBy), entity.createdAt, entity.updatedAt,
                entity.version, entity.deleted, entity.deletedAt,
                entity.deletedBy == null ? null : UserId.of(entity.deletedBy), revisions);
    }

    public ExpenseEntity toEntity(Expense expense, ExpenseEntity existing) {
        ExpenseEntity entity = existing == null ? new ExpenseEntity() : existing;
        entity.id = expense.id().value();
        entity.groupId = expense.groupId().map(GroupId::value).orElse(null);
        entity.description = expense.description();
        entity.notes = expense.notes();
        entity.totalAmount = expense.total().amount();
        entity.currency = expense.total().currency().code();
        entity.expenseDate = expense.date();
        entity.category = expense.category().name();
        entity.splitStrategy = expense.splitStrategy().name();
        entity.createdBy = expense.createdBy().value();
        entity.createdAt = expense.createdAt();
        entity.updatedAt = expense.updatedAt();
        entity.version = expense.version();
        entity.deleted = expense.deleted();
        entity.deletedAt = expense.deletedAt();
        entity.deletedBy = expense.deletedBy() == null ? null : expense.deletedBy().value();

        syncPayers(expense, entity);
        syncSplits(expense, entity);
        syncRevisions(expense, entity);
        return entity;
    }

    /**
     * Aggiorna le righe esistenti al posto di cancellarle e riscriverle: Hibernate emette gli
     * insert prima dei delete, e un ciclo "svuota e reinserisci" violerebbe il vincolo di unicita'
     * su (spesa, utente).
     */
    private void syncPayers(Expense expense, ExpenseEntity entity) {
        Map<UUID, ExpensePayerEntity> byUser = entity.payers.stream()
                .collect(Collectors.toMap(p -> p.userId, Function.identity(), (a, b) -> a));

        List<ExpensePayerEntity> updated = new ArrayList<>();
        for (Payer payer : expense.payers()) {
            ExpensePayerEntity row = Optional.ofNullable(byUser.get(payer.userId().value()))
                    .orElseGet(() -> {
                        ExpensePayerEntity created = new ExpensePayerEntity();
                        created.id = UUID.randomUUID();
                        created.expense = entity;
                        created.userId = payer.userId().value();
                        return created;
                    });
            row.amount = payer.amount().amount();
            row.currency = payer.amount().currency().code();
            updated.add(row);
        }
        entity.payers.clear();
        entity.payers.addAll(updated);
    }

    private void syncSplits(Expense expense, ExpenseEntity entity) {
        Map<UUID, ExpenseSplitEntity> byUser = entity.splits.stream()
                .collect(Collectors.toMap(s -> s.userId, Function.identity(), (a, b) -> a));

        List<ExpenseSplitEntity> updated = new ArrayList<>();
        for (Share share : expense.splits()) {
            ExpenseSplitEntity row = Optional.ofNullable(byUser.get(share.userId().value()))
                    .orElseGet(() -> {
                        ExpenseSplitEntity created = new ExpenseSplitEntity();
                        created.id = UUID.randomUUID();
                        created.expense = entity;
                        created.userId = share.userId().value();
                        return created;
                    });
            row.amount = share.owed().amount();
            row.currency = share.owed().currency().code();
            row.inputKind = share.input().kind().name();
            row.inputValue = share.input().value();
            updated.add(row);
        }
        entity.splits.clear();
        entity.splits.addAll(updated);
    }

    /** Lo storico e' append-only: si aggiungono solo le revisioni non ancora persistite. */
    private void syncRevisions(Expense expense, ExpenseEntity entity) {
        int highestPersisted = entity.revisions.stream()
                .mapToInt(r -> r.revisionNo)
                .max()
                .orElse(0);

        for (ExpenseRevision revision : expense.revisions()) {
            if (revision.revisionNo() <= highestPersisted) {
                continue;
            }
            ExpenseRevisionEntity row = new ExpenseRevisionEntity();
            row.id = UUID.randomUUID();
            row.expense = entity;
            row.revisionNo = revision.revisionNo();
            row.type = revision.type().name();
            row.actorId = revision.actor().value();
            row.at = revision.at();
            row.changes = writeChanges(revision.changes());
            entity.revisions.add(row);
        }
    }

    private List<FieldChange> readChanges(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, CHANGES_TYPE);
        } catch (Exception e) {
            throw new IllegalStateException("Storico modifiche illeggibile: " + json, e);
        }
    }

    private String writeChanges(List<FieldChange> changes) {
        try {
            return objectMapper.writeValueAsString(changes);
        } catch (Exception e) {
            throw new IllegalStateException("Storico modifiche non serializzabile", e);
        }
    }
}
