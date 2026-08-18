package com.splitwise.adapter.rest;

import com.splitwise.adapter.rest.dto.BalanceDtos;
import com.splitwise.adapter.rest.mapper.RestMapper;
import com.splitwise.application.port.in.balance.GetGroupBalancesUseCase;
import com.splitwise.application.port.in.balance.GetSimplifiedDebtsUseCase;
import com.splitwise.domain.group.GroupId;
import com.splitwise.domain.user.UserId;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/groups/{groupId}")
public class BalanceController {

    private final GetGroupBalancesUseCase balances;
    private final GetSimplifiedDebtsUseCase simplifiedDebts;

    public BalanceController(GetGroupBalancesUseCase balances, GetSimplifiedDebtsUseCase simplifiedDebts) {
        this.balances = balances;
        this.simplifiedDebts = simplifiedDebts;
    }

    @GetMapping("/balances")
    public BalanceDtos.GroupBalancesResponse balances(@AuthenticationPrincipal UserId actor,
                                                      @PathVariable UUID groupId) {
        return RestMapper.toResponse(balances.balances(actor, GroupId.of(groupId)));
    }

    /** Transazioni proposte per chiudere i conti, calcolate separatamente per ciascuna valuta. */
    @GetMapping("/settlements/suggested")
    public BalanceDtos.SimplifiedDebtsResponse suggested(@AuthenticationPrincipal UserId actor,
                                                         @PathVariable UUID groupId) {
        return RestMapper.toResponse(simplifiedDebts.suggestedSettlements(actor, GroupId.of(groupId)));
    }
}
