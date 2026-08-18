package com.splitwise.adapter.persistence.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "expenses")
public class ExpenseEntity {

    @Id
    public UUID id;

    @Column(name = "group_id")
    public UUID groupId;

    @Column(nullable = false)
    public String description;

    @Column(columnDefinition = "text")
    public String notes;

    @Column(name = "total_amount", nullable = false)
    public BigDecimal totalAmount;

    @Column(nullable = false, length = 3)
    public String currency;

    @Column(name = "expense_date", nullable = false)
    public LocalDate expenseDate;

    @Column(nullable = false)
    public String category;

    @Column(name = "split_strategy", nullable = false)
    public String splitStrategy;

    @Column(name = "created_by", nullable = false)
    public UUID createdBy;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    public Instant updatedAt;

    /** Versione di dominio: la incrementa l'aggregato a ogni modifica, ed e' quella esposta via ETag. */
    @Column(nullable = false)
    public long version;

    /**
     * Versione tecnica gestita da Hibernate. E' distinta da {@code version} perche' risolve un
     * problema diverso: {@code version} serve al client per non sovrascrivere modifiche altrui,
     * questa impedisce a due transazioni concorrenti di sovrascriversi a vicenda nel database.
     */
    @Version
    @Column(name = "lock_version", nullable = false)
    public long lockVersion;

    @Column(nullable = false)
    public boolean deleted;

    @Column(name = "deleted_at")
    public Instant deletedAt;

    @Column(name = "deleted_by")
    public UUID deletedBy;

    // Collezioni pigre con caricamento a lotti: su una pagina di spese Hibernate emette tre query
    // aggiuntive in tutto invece di tre per riga, senza il prodotto cartesiano di un fetch join
    // multiplo. Le letture dell'adapter avvengono dentro una transazione, quindi il lazy e' sicuro.
    @OneToMany(mappedBy = "expense", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 100)
    public List<ExpensePayerEntity> payers = new ArrayList<>();

    @OneToMany(mappedBy = "expense", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 100)
    public List<ExpenseSplitEntity> splits = new ArrayList<>();

    @OneToMany(mappedBy = "expense", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 100)
    public List<ExpenseRevisionEntity> revisions = new ArrayList<>();
}
