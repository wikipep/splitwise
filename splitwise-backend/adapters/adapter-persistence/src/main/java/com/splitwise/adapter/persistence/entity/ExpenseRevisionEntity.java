package com.splitwise.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "expense_revisions")
public class ExpenseRevisionEntity {

    @Id
    public UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expense_id", nullable = false)
    public ExpenseEntity expense;

    @Column(name = "revision_no", nullable = false)
    public int revisionNo;

    @Column(nullable = false)
    public String type;

    @Column(name = "actor_id", nullable = false)
    public UUID actorId;

    @Column(name = "at", nullable = false)
    public Instant at;

    /** Elenco delle differenze serializzato in JSON. */
    @Column(nullable = false, columnDefinition = "text")
    public String changes;
}
