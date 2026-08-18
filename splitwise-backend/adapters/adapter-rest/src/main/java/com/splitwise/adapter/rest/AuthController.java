package com.splitwise.adapter.rest;

import com.splitwise.adapter.rest.dto.AuthDtos;
import com.splitwise.adapter.rest.mapper.RestMapper;
import com.splitwise.application.port.in.auth.AuthenticateUserUseCase;
import com.splitwise.application.port.in.auth.RegisterUserUseCase;
import com.splitwise.domain.shared.CurrencyCode;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final CurrencyCode FALLBACK_CURRENCY = CurrencyCode.of("EUR");

    private final RegisterUserUseCase registerUser;
    private final AuthenticateUserUseCase authenticate;

    public AuthController(RegisterUserUseCase registerUser, AuthenticateUserUseCase authenticate) {
        this.registerUser = registerUser;
        this.authenticate = authenticate;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthDtos.TokenResponse register(@Valid @RequestBody AuthDtos.RegisterRequest request) {
        return RestMapper.toResponse(registerUser.register(new RegisterUserUseCase.Command(
                request.name(), request.email(), request.password(),
                request.defaultCurrency() == null
                        ? FALLBACK_CURRENCY
                        : CurrencyCode.of(request.defaultCurrency()))));
    }

    @PostMapping("/login")
    public AuthDtos.TokenResponse login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        return RestMapper.toResponse(authenticate.login(
                new AuthenticateUserUseCase.Credentials(request.email(), request.password())));
    }

    @PostMapping("/refresh")
    public AuthDtos.TokenResponse refresh(@Valid @RequestBody AuthDtos.RefreshRequest request) {
        return RestMapper.toResponse(authenticate.refresh(request.refreshToken()));
    }
}
