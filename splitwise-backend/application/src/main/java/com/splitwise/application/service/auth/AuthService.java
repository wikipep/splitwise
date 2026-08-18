package com.splitwise.application.service.auth;

import com.splitwise.application.common.AuthenticationException;
import com.splitwise.application.common.NotFoundException;
import com.splitwise.application.dto.AuthResult;
import com.splitwise.application.dto.UserView;
import com.splitwise.application.port.in.auth.AuthenticateUserUseCase;
import com.splitwise.application.port.in.auth.RegisterUserUseCase;
import com.splitwise.application.port.out.persistence.UserRepository;
import com.splitwise.application.port.out.security.PasswordHasher;
import com.splitwise.application.port.out.security.TokenIssuer;
import com.splitwise.application.port.out.system.ClockPort;
import com.splitwise.application.port.out.system.IdGenerator;
import com.splitwise.application.port.out.system.TransactionRunner;
import com.splitwise.domain.user.Email;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;
import com.splitwise.domain.user.UserStatus;

import java.util.Optional;

/**
 * Registrazione e autenticazione.
 * <p>
 * Il caso interessante e' la registrazione di chi era gia' stato invitato: l'account fantasma non
 * viene duplicato ma rivendicato, cosi' le spese registrate a suo nome prima dell'iscrizione
 * restano collegate alla stessa identita'.
 */
public class AuthService implements RegisterUserUseCase, AuthenticateUserUseCase {

    private final UserRepository users;
    private final PasswordHasher passwordHasher;
    private final TokenIssuer tokenIssuer;
    private final TransactionRunner transaction;
    private final IdGenerator ids;
    private final ClockPort clock;

    public AuthService(UserRepository users, PasswordHasher passwordHasher, TokenIssuer tokenIssuer,
                       TransactionRunner transaction, IdGenerator ids, ClockPort clock) {
        this.users = users;
        this.passwordHasher = passwordHasher;
        this.tokenIssuer = tokenIssuer;
        this.transaction = transaction;
        this.ids = ids;
        this.clock = clock;
    }

    @Override
    public AuthResult register(Command command) {
        Email email = Email.of(command.email());
        String hash = passwordHasher.hash(command.password());

        User user = transaction.inTransaction(() -> {
            Optional<User> existing = users.findByEmail(email);
            if (existing.isPresent()) {
                User found = existing.get();
                if (found.status() != UserStatus.GHOST) {
                    throw AuthenticationException.emailAlreadyRegistered(email.value());
                }
                return users.save(found.claim(command.name(), hash));
            }
            return users.save(User.register(UserId.of(ids.newId()), command.name(), email,
                    command.defaultCurrency(), hash, clock.now()));
        });

        return issue(user);
    }

    @Override
    public AuthResult login(Credentials credentials) {
        User user = users.findByEmail(Email.of(credentials.email()))
                .orElseThrow(AuthenticationException::invalidCredentials);

        if (!user.canAuthenticate()
                || !passwordHasher.matches(credentials.password(), user.passwordHash().orElseThrow())) {
            throw AuthenticationException.invalidCredentials();
        }
        return issue(user);
    }

    @Override
    public AuthResult refresh(String refreshToken) {
        UserId userId = tokenIssuer.verifyRefreshToken(refreshToken);
        User user = users.findById(userId).orElseThrow(() -> NotFoundException.user(userId));
        if (!user.canAuthenticate()) {
            throw AuthenticationException.invalidToken();
        }
        return issue(user);
    }

    private AuthResult issue(User user) {
        TokenIssuer.Tokens tokens = tokenIssuer.issue(user);
        return new AuthResult(tokens.accessToken(), tokens.refreshToken(), tokens.expiresInSeconds(),
                UserView.from(user));
    }
}
