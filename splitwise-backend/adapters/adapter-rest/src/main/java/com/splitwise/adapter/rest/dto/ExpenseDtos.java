package com.splitwise.adapter.rest.dto;

import com.splitwise.domain.ledger.ExpenseCategory;
import com.splitwise.domain.ledger.ExpenseRevision;
import com.splitwise.domain.ledger.SplitStrategy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** DTO HTTP delle spese. Sono di trasporto: non contengono logica oltre alla validazione formale. */
public final class ExpenseDtos {

    private ExpenseDtos() {
    }

    public record CreateRequest(
            @NotBlank @Size(max = 500) String description,
            @Size(max = 5000) String notes,
            @NotNull @Valid MoneyDto total,
            @NotNull LocalDate date,
            ExpenseCategory category,
            @NotEmpty @Valid List<PayerDto> payers,
            @NotNull @Valid SplitDto split) {
    }

    public record UpdateRequest(
            @NotBlank @Size(max = 500) String description,
            @Size(max = 5000) String notes,
            @NotNull @Valid MoneyDto total,
            @NotNull LocalDate date,
            ExpenseCategory category,
            @NotEmpty @Valid List<PayerDto> payers,
            @NotNull @Valid SplitDto split) {
    }

    public record PayerDto(@NotNull UUID userId, @NotNull @Valid MoneyDto amount) {
    }

    /**
     * L'intento di suddivisione, non le quote gia' calcolate.
     * <p>
     * Il significato di {@code value} dipende dalla strategia: percentuale, numero di quote,
     * importo esatto, aggiustamento. Per {@code EQUAL} va omesso.
     */
    public record SplitDto(@NotNull SplitStrategy strategy,
                           @NotEmpty @Valid List<ParticipantDto> participants) {
    }

    public record ParticipantDto(@NotNull UUID userId, BigDecimal value) {
    }

    public record Response(UUID id,
                           UUID groupId,
                           String description,
                           String notes,
                           MoneyDto total,
                           LocalDate date,
                           ExpenseCategory category,
                           SplitStrategy splitStrategy,
                           List<PayerResponse> payers,
                           List<ShareResponse> splits,
                           List<AmountResponse> netEffect,
                           long version,
                           UserRefDto createdBy,
                           Instant createdAt,
                           Instant updatedAt,
                           boolean deleted) {
    }

    public record PayerResponse(UserRefDto user, MoneyDto amount) {
    }

    public record ShareResponse(UserRefDto user, MoneyDto owed, ShareInputResponse input) {
    }

    public record ShareInputResponse(SplitStrategy kind, BigDecimal value) {
    }

    public record AmountResponse(UserRefDto user, MoneyDto amount) {
    }

    public record RevisionResponse(int revisionNo,
                                   ExpenseRevision.RevisionType type,
                                   UserRefDto actor,
                                   Instant at,
                                   List<ChangeResponse> changes) {
    }

    public record ChangeResponse(String field, String oldValue, String newValue) {
    }
}
