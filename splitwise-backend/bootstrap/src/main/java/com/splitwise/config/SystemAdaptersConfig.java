package com.splitwise.config;

import com.splitwise.adapter.security.BCryptPasswordHasher;
import com.splitwise.adapter.security.JwtTokenAdapter;
import com.splitwise.application.port.out.security.AccessTokenVerifier;
import com.splitwise.application.port.out.security.PasswordHasher;
import com.splitwise.application.port.out.security.TokenIssuer;
import com.splitwise.application.port.out.system.ClockPort;
import com.splitwise.application.port.out.system.IdGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Adapter di sistema e di sicurezza.
 * <p>
 * Orologio e generatore di identificativi sono minuscoli ma stanno comunque dietro una porta:
 * e' cio' che rende i casi d'uso verificabili con tempo e id prevedibili invece che con attese
 * e confronti approssimati.
 */
@Configuration
public class SystemAdaptersConfig {

    @Bean
    public ClockPort clockPort() {
        Clock clock = Clock.systemUTC();
        return new ClockPort() {
            @Override
            public Instant now() {
                return clock.instant();
            }

            @Override
            public LocalDate today() {
                return LocalDate.now(clock);
            }
        };
    }

    @Bean
    public IdGenerator idGenerator() {
        return UUID::randomUUID;
    }

    @Bean
    public PasswordHasher passwordHasher(SplitwiseProperties properties) {
        return new BCryptPasswordHasher(properties.security().bcryptStrength());
    }

    /**
     * Un'unica istanza soddisfa sia {@link TokenIssuer} sia {@link AccessTokenVerifier}: restano
     * due porte distinte, perche' hanno consumatori diversi (il caso d'uso di autenticazione e il
     * filtro HTTP), ma condividono chiave e configurazione, quindi un solo bean le serve entrambe.
     */
    @Bean
    public JwtTokenAdapter jwtTokenAdapter(SplitwiseProperties properties) {
        SplitwiseProperties.Jwt jwt = properties.jwt();
        return new JwtTokenAdapter(jwt.secret(), jwt.accessTtl(), jwt.refreshTtl(), jwt.issuer());
    }
}
