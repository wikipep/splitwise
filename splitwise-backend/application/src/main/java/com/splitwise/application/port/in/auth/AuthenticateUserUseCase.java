package com.splitwise.application.port.in.auth;

import com.splitwise.application.dto.AuthResult;

public interface AuthenticateUserUseCase {

    AuthResult login(Credentials credentials);

    AuthResult refresh(String refreshToken);

    record Credentials(String email, String password) {
    }
}
