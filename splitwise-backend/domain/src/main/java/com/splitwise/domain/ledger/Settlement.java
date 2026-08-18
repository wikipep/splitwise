package com.splitwise.domain.ledger;

import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.Money;
import com.splitwise.domain.shared.exception.InvalidAmountException;
import com.splitwise.domain.shared.exception.SelfSettlementException;
import com.splitwise.domain.user.UserId;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Rimborso registrato fra due utenti.
 * <p>
 * Non muove denaro: registra che il denaro si e' mosso fuori dall'applicazione. Ai fini del
 * calcolo dei saldi e' un movimento del ledger in cui chi paga contribuisce l'intero importo
 * e chi riceve se lo vede imputato per intero.
 */
public final class Settlement implements LedgerEntry {

    private final SettlementId id;
    private final GroupId groupId;
    private final UserId fromUserId;
    private final UserId toUserId;
    private final Money amount;
    private final LocalDate settledOn;
    private final SettlementMethod method;
    private final String notes;
    private final UserId createdBy;
    private final Instant createdAt;
    private final long version;
    private final boolean deleted;

    private Settlement(SettlementId id, GroupId groupId, UserId fromUserId, UserId toUserId, Money amount,
                       LocalDate settledOn, SettlementMethod method, String notes, UserId createdBy,
                       Instant createdAt, long version, boolean deleted) {
        this.id = Objects.requireNonNull(id, "id");
        this.groupId = groupId;
        this.fromUserId = Objects.requireNonNull(fromUserId, "fromUserId");
        this.toUserId = Objects.requireNonNull(toUserId, "toUserId");
        this.amount = Objects.requireNonNull(amount, "amount");
        this.settledOn = Objects.requireNonNull(settledOn, "settledOn");
        this.method = method == null ? SettlementMethod.OTHER : method;
        this.notes = notes;
        this.createdBy = Objects.requireNonNull(createdBy, "createdBy");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.version = version;
        this.deleted = deleted;

        if (fromUserId.equals(toUserId)) {
            throw new SelfSettlementException("Pagante e beneficiario del rimborso coincidono");
        }
        if (!amount.isPositive()) {
            throw new InvalidAmountException("L'importo del rimborso deve essere positivo: " + amount);
        }
    }

    public static Settlement record(SettlementId id, GroupId groupId, UserId fromUserId, UserId toUserId,
                                    Money amount, LocalDate settledOn, SettlementMethod method,
                                    String notes, UserId createdBy, Instant now) {
        return new Settlement(id, groupId, fromUserId, toUserId, amount, settledOn, method, notes,
                createdBy, now, 1L, false);
    }

    public static Settlement restore(SettlementId id, GroupId groupId, UserId fromUserId, UserId toUserId,
                                     Money amount, LocalDate settledOn, SettlementMethod method,
                                     String notes, UserId createdBy, Instant createdAt, long version,
                                     boolean deleted) {
        return new Settlement(id, groupId, fromUserId, toUserId, amount, settledOn, method, notes,
                createdBy, createdAt, version, deleted);
    }

    public Settlement softDelete() {
        return new Settlement(id, groupId, fromUserId, toUserId, amount, settledOn, method, notes,
                createdBy, createdAt, version + 1, true);
    }

    @Override
    public CurrencyCode currency() {
        return amount.currency();
    }

    @Override
    public boolean deleted() {
        return deleted;
    }

    @Override
    public Map<UserId, Money> contributions() {
        return Map.of(fromUserId, amount);
    }

    @Override
    public Map<UserId, Money> allocations() {
        return Map.of(toUserId, amount);
    }

    public SettlementId id() {
        return id;
    }

    public Optional<GroupId> groupId() {
        return Optional.ofNullable(groupId);
    }

    public UserId fromUserId() {
        return fromUserId;
    }

    public UserId toUserId() {
        return toUserId;
    }

    public Money amount() {
        return amount;
    }

    public LocalDate settledOn() {
        return settledOn;
    }

    public SettlementMethod method() {
        return method;
    }

    public String notes() {
        return notes;
    }

    public UserId createdBy() {
        return createdBy;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public long version() {
        return version;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Settlement other && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
