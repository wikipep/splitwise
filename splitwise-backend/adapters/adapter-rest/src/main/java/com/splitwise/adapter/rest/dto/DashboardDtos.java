package com.splitwise.adapter.rest.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class DashboardDtos {

    private DashboardDtos() {
    }

    public record DashboardResponse(Totals totals, List<GroupSummary> groups, List<FriendSummary> friends) {
    }

    public record Totals(List<MoneyDto> youAreOwed, List<MoneyDto> youOwe) {
    }

    public record GroupSummary(UUID groupId, String name, List<MoneyDto> yourBalance) {
    }

    public record FriendSummary(UserRefDto user, List<MoneyDto> balance) {
    }

    public record ActivityResponse(UUID id,
                                   UUID actorId,
                                   UUID groupId,
                                   String subjectType,
                                   String subjectId,
                                   String type,
                                   String summary,
                                   Map<String, String> payload,
                                   Instant at) {
    }
}
