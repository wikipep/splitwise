package com.splitwise.application.dto;

public record AuthResult(String accessToken, String refreshToken, long expiresInSeconds, UserView user) {
}
