package com.splitwise.adapter.rest.dto;

import com.splitwise.domain.group.GroupRole;
import com.splitwise.domain.group.GroupType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class GroupDtos {

    private GroupDtos() {
    }

    public record CreateRequest(@NotBlank @Size(max = 200) String name,
                                GroupType type,
                                @NotNull @Pattern(regexp = "^[A-Za-z]{3}$") String defaultCurrency,
                                Boolean simplifyDebts,
                                @Valid List<MemberInviteDto> invites) {
    }

    public record MemberInviteDto(@Size(max = 200) String name, @NotBlank @Email String email) {
    }

    public record UpdateRequest(@Size(max = 200) String name,
                                @Pattern(regexp = "^[A-Za-z]{3}$") String defaultCurrency,
                                Boolean simplifyDebts) {
    }

    public record AddMemberRequest(@Size(max = 200) String name, @NotBlank @Email String email) {
    }

    public record Response(UUID id,
                           String name,
                           GroupType type,
                           String defaultCurrency,
                           boolean simplifyDebts,
                           List<MemberResponse> members,
                           List<MoneyDto> viewerBalance,
                           Instant createdAt) {
    }

    public record MemberResponse(UserRefDto user, GroupRole role, Instant joinedAt) {
    }
}
