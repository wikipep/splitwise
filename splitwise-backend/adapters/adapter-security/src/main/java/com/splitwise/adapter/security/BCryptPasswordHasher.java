package com.splitwise.adapter.security;

import com.splitwise.application.port.out.security.PasswordHasher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Hashing delle password con BCrypt.
 * <p>
 * Il costo (numero di round) e' configurabile: va alzato nel tempo, seguendo l'hardware. Il
 * dominio non se ne accorge, perche' vede solo la stringa risultante.
 */
public class BCryptPasswordHasher implements PasswordHasher {

    private final BCryptPasswordEncoder encoder;

    public BCryptPasswordHasher(int strength) {
        this.encoder = new BCryptPasswordEncoder(strength);
    }

    @Override
    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String hash) {
        return encoder.matches(rawPassword, hash);
    }
}
