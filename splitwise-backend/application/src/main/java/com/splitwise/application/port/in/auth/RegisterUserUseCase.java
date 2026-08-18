package com.splitwise.application.port.in.auth;

import com.splitwise.application.dto.AuthResult;
import com.splitwise.domain.shared.CurrencyCode;

public interface RegisterUserUseCase {

    AuthResult register(Command command);

    record Command(String name, String email, String password, CurrencyCode defaultCurrency) {
    }
}
