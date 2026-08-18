package com.splitwise.adapter.rest;

import com.splitwise.adapter.rest.dto.SettlementDtos;
import com.splitwise.adapter.rest.mapper.RestMapper;
import com.splitwise.application.dto.RecordSettlementResult;
import com.splitwise.application.port.in.settlement.DeleteSettlementUseCase;
import com.splitwise.application.port.in.settlement.RecordSettlementUseCase;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.ledger.SettlementId;
import com.splitwise.domain.ledger.SettlementMethod;
import com.splitwise.domain.user.UserId;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class SettlementController {

    private final RecordSettlementUseCase recordSettlement;
    private final DeleteSettlementUseCase deleteSettlement;

    public SettlementController(RecordSettlementUseCase recordSettlement,
                                DeleteSettlementUseCase deleteSettlement) {
        this.recordSettlement = recordSettlement;
        this.deleteSettlement = deleteSettlement;
    }

    @PostMapping("/groups/{groupId}/settlements")
    public ResponseEntity<SettlementDtos.RecordResponse> record(
            @AuthenticationPrincipal UserId actor,
            @PathVariable UUID groupId,
            @Valid @RequestBody SettlementDtos.CreateRequest request) {

        RecordSettlementResult result = recordSettlement.record(new RecordSettlementUseCase.Command(
                actor, GroupId.of(groupId), UserId.of(request.fromUserId()),
                UserId.of(request.toUserId()), request.amount().toDomain(), request.date(),
                request.method() == null ? SettlementMethod.OTHER : request.method(), request.notes()));

        return ResponseEntity
                .created(URI.create("/api/v1/settlements/" + result.settlement().id()))
                .body(RestMapper.toResponse(result));
    }

    @DeleteMapping("/settlements/{settlementId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserId actor,
                                       @PathVariable UUID settlementId) {
        deleteSettlement.delete(actor, SettlementId.of(settlementId));
        return ResponseEntity.noContent().build();
    }
}
