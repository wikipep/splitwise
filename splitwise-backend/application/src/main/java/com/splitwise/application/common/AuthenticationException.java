package com.splitwise.application.common;

public class AuthenticationException extends ApplicationException {

    public AuthenticationException(String code, String message) {
        super(code, message);
    }

    public static AuthenticationException invalidCredentials() {
        return new AuthenticationException("invalid-credentials", "Email o password non validi");
    }

    public static AuthenticationException emailAlreadyRegistered(String email) {
        return new AuthenticationException("email-already-registered",
                "Esiste gia' un account per " + email);
    }

    public static AuthenticationException invalidToken() {
        return new AuthenticationException("invalid-token", "Token non valido o scaduto");
    }
}
