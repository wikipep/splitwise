package com.splitwise.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "expense_splits")
public class ExpenseSplitEntity {

    @Id
    public UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expense_id", nullable = false)
    public ExpenseEntity expense;

    @Column(name = "user_id", nullable = false)
    public UUID userId;

    @Column(nullable = false)
    public BigDecimal amount;

    @Column(nullable = false, length = 3)
    public String currency;

    /** Strategia e valore inseriti dall'utente: servono a riaprire il form come l'aveva compilato. */
    @Column(name = "input_kind", nullable = false)
    public String inputKind;

    @Column(name = "input_value")
    public BigDecimal inputValue;
}
