package com.splitwise.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "settlements")
public class SettlementEntity {

    @Id
    public UUID id;

    @Column(name = "group_id")
    public UUID groupId;

    @Column(name = "from_user_id", nullable = false)
    public UUID fromUserId;

    @Column(name = "to_user_id", nullable = false)
    public UUID toUserId;

    @Column(nullable = false)
    public BigDecimal amount;

    @Column(nullable = false, length = 3)
    public String currency;

    @Column(name = "settled_on", nullable = false)
    public LocalDate settledOn;

    @Column(nullable = false)
    public String method;

    @Column(columnDefinition = "text")
    public String notes;

    @Column(name = "created_by", nullable = false)
    public UUID createdBy;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt;

    @Column(nullable = false)
    public long version;

    @Version
    @Column(name = "lock_version", nullable = false)
    public long lockVersion;

    @Column(nullable = false)
    public boolean deleted;
}
