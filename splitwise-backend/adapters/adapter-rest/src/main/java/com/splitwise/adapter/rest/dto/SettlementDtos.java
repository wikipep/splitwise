package com.splitwise.adapter.rest.dto;

import com.splitwise.domain.ledger.SettlementMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class SettlementDtos {

    private SettlementDtos() {
    }

    public record CreateRequest(@NotNull UUID fromUserId,
                                @NotNull UUID toUserId,
                                @NotNull @Valid MoneyDto amount,
                                @NotNull LocalDate date,
                                SettlementMethod method,
                                @Size(max = 1000) String notes) {
    }

    public record Response(UUID id,
                           UUID groupId,
                           UserRefDto from,
                           UserRefDto to,
                           MoneyDto amount,
                           LocalDate settledOn,
                           SettlementMethod method,
                           String notes,
                           Instant createdAt,
                           boolean deleted) {
    }

    /**
     * La risposta include i saldi aggiornati: l'app aggiorna la schermata senza una seconda
     * chiamata. I {@code warnings} non bloccano l'operazione, la commentano.
     */
    public record RecordResponse(Response settlement,
                                 BalanceDtos.GroupBalancesResponse balancesAfter,
                                 List<WarningResponse> warnings) {
    }

    public record WarningResponse(String code, String message) {
    }
}
