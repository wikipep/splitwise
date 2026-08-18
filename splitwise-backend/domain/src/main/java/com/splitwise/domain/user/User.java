package com.splitwise.domain.user;

import com.splitwise.domain.shared.CurrencyCode;
import com.splitwise.domain.shared.exception.InvalidGroupStateException;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Aggregate root dell'identita'.
 * <p>
 * Immutabile: ogni transizione restituisce una nuova istanza. La password e' presente solo come
 * hash opaco; il dominio non conosce l'algoritmo, che vive dietro la porta {@code PasswordHasher}.
 */
public final class User {

    private final UserId id;
    private final String name;
    private final Email email;
    private final UserStatus status;
    private final CurrencyCode defaultCurrency;
    private final String passwordHash;
    private final String avatarUrl;
    private final String locale;
    private final Instant createdAt;

    private User(UserId id, String name, Email email, UserStatus status, CurrencyCode defaultCurrency,
                 String passwordHash, String avatarUrl, String locale, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = requireName(name);
        this.email = Objects.requireNonNull(email, "email");
        this.status = Objects.requireNonNull(status, "status");
        this.defaultCurrency = Objects.requireNonNull(defaultCurrency, "defaultCurrency");
        this.passwordHash = passwordHash;
        this.avatarUrl = avatarUrl;
        this.locale = locale == null ? "it-IT" : locale;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");

        if (status == UserStatus.ACTIVE && (passwordHash == null || passwordHash.isBlank())) {
            throw new InvalidGroupStateException("Un utente attivo deve avere credenziali");
        }
        if (status == UserStatus.GHOST && passwordHash != null) {
            throw new InvalidGroupStateException("Un utente fantasma non puo' avere credenziali");
        }
    }

    /** Registrazione ordinaria con credenziali. */
    public static User register(UserId id, String name, Email email, CurrencyCode defaultCurrency,
                                String passwordHash, Instant now) {
        return new User(id, name, email, UserStatus.ACTIVE, defaultCurrency, passwordHash, null, null, now);
    }

    /** Utente creato da un invito: partecipa alle spese prima ancora di registrarsi. */
    public static User ghost(UserId id, String name, Email email, CurrencyCode defaultCurrency, Instant now) {
        return new User(id, name, email, UserStatus.GHOST, defaultCurrency, null, null, null, now);
    }

    public static User restore(UserId id, String name, Email email, UserStatus status,
                               CurrencyCode defaultCurrency, String passwordHash, String avatarUrl,
                               String locale, Instant createdAt) {
        return new User(id, name, email, status, defaultCurrency, passwordHash, avatarUrl, locale, createdAt);
    }

    /**
     * Rivendicazione di un account fantasma al primo accesso: l'identita' resta la stessa, quindi
     * tutte le spese gia' registrate a suo nome restano valide.
     */
    public User claim(String name, String passwordHash) {
        if (status != UserStatus.GHOST) {
            throw new InvalidGroupStateException("Solo un utente fantasma puo' essere rivendicato");
        }
        return new User(id, name == null ? this.name : name, email, UserStatus.ACTIVE,
                defaultCurrency, passwordHash, avatarUrl, locale, createdAt);
    }

    public User updateProfile(String name, CurrencyCode defaultCurrency, String avatarUrl, String locale) {
        return new User(id,
                name == null ? this.name : name,
                email,
                status,
                defaultCurrency == null ? this.defaultCurrency : defaultCurrency,
                passwordHash,
                avatarUrl == null ? this.avatarUrl : avatarUrl,
                locale == null ? this.locale : locale,
                createdAt);
    }

    public boolean canAuthenticate() {
        return status == UserStatus.ACTIVE && passwordHash != null;
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidGroupStateException("Il nome utente non puo' essere vuoto");
        }
        return name.trim();
    }

    public UserId id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Email email() {
        return email;
    }

    public UserStatus status() {
        return status;
    }

    public CurrencyCode defaultCurrency() {
        return defaultCurrency;
    }

    public Optional<String> passwordHash() {
        return Optional.ofNullable(passwordHash);
    }

    public String avatarUrl() {
        return avatarUrl;
    }

    public String locale() {
        return locale;
    }

    public Instant createdAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof User other && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
