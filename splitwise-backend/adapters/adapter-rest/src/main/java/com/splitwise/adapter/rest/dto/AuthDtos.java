package com.splitwise.adapter.rest.dto;

import com.splitwise.domain.user.UserStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(@NotBlank @Size(max = 200) String name,
                                  @NotBlank @Email String email,
                                  @NotBlank @Size(min = 10, max = 200) String password,
                                  @Pattern(regexp = "^[A-Za-z]{3}$") String defaultCurrency) {
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    public record TokenResponse(String accessToken, String refreshToken, long expiresIn,
                                UserResponse user) {
    }

    public record UserResponse(UUID id, String name, String email, String defaultCurrency,
                               String avatarUrl, String locale, UserStatus status) {
    }

    public record UpdateProfileRequest(@Size(max = 200) String name,
                                       @Pattern(regexp = "^[A-Za-z]{3}$") String defaultCurrency,
                                       String avatarUrl,
                                       String locale) {
    }
}
