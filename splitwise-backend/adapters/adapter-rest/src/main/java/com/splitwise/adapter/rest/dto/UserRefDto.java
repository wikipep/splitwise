package com.splitwise.adapter.rest.dto;

import com.splitwise.application.dto.UserRef;

import java.util.UUID;

public record UserRefDto(UUID id, String name, String avatarUrl, boolean ghost) {

    public static UserRefDto from(UserRef ref) {
        return new UserRefDto(ref.id().value(), ref.name(), ref.avatarUrl(), ref.ghost());
    }
}
