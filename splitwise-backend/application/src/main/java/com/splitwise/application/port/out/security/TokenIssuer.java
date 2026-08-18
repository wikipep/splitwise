package com.splitwise.application.port.out.security;

import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;

public interface TokenIssuer {

    Tokens issue(User user);

    /** @return l'utente a cui appartiene il refresh token, se valido */
    UserId verifyRefreshToken(String refreshToken);

    record Tokens(String accessToken, String refreshToken, long expiresInSeconds) {
    }
}
