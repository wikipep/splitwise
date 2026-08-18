package com.splitwise.adapter.security;

import com.splitwise.application.common.AuthenticationException;
import com.splitwise.application.port.out.security.AccessTokenVerifier;
import com.splitwise.application.port.out.security.TokenIssuer;
import com.splitwise.domain.user.User;
import com.splitwise.domain.user.UserId;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * Emissione e verifica dei token JWT.
 * <p>
 * Access token a vita breve e refresh token a vita lunga, distinti da una claim {@code typ}: senza
 * quella distinzione un refresh token varrebbe come token di accesso, annullando il vantaggio di
 * tenere corta la vita del primo.
 */
public class JwtTokenAdapter implements TokenIssuer, AccessTokenVerifier {

    private static final String TYPE_CLAIM = "typ";
    private static final String ACCESS = "access";
    private static final String REFRESH = "refresh";

    private final SecretKey key;
    private final Duration accessTtl;
    private final Duration refreshTtl;
    private final String issuer;

    public JwtTokenAdapter(String secret, Duration accessTtl, Duration refreshTtl, String issuer) {
        byte[] material = secret.getBytes(StandardCharsets.UTF_8);
        if (material.length < 32) {
            throw new IllegalArgumentException(
                    "Il segreto JWT deve essere di almeno 32 byte: configurare SPLITWISE_JWT_SECRET");
        }
        this.key = Keys.hmacShaKeyFor(material);
        this.accessTtl = accessTtl;
        this.refreshTtl = refreshTtl;
        this.issuer = issuer;
    }

    @Override
    public Tokens issue(User user) {
        Instant now = Instant.now();
        return new Tokens(
                token(user.id(), ACCESS, now, accessTtl),
                token(user.id(), REFRESH, now, refreshTtl),
                accessTtl.toSeconds());
    }

    @Override
    public UserId verifyAccessToken(String accessToken) {
        return subjectOf(accessToken, ACCESS);
    }

    @Override
    public UserId verifyRefreshToken(String refreshToken) {
        return subjectOf(refreshToken, REFRESH);
    }

    private String token(UserId userId, String type, Instant now, Duration ttl) {
        return Jwts.builder()
                .subject(userId.toString())
                .issuer(issuer)
                .claim(TYPE_CLAIM, type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }

    private UserId subjectOf(String token, String expectedType) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(issuer)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            if (!expectedType.equals(claims.get(TYPE_CLAIM, String.class))) {
                throw AuthenticationException.invalidToken();
            }
            return UserId.of(claims.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            throw AuthenticationException.invalidToken();
        }
    }
}
