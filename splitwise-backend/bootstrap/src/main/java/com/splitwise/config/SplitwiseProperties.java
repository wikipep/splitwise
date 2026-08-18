package com.splitwise.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "splitwise")
public record SplitwiseProperties(Jwt jwt, Security security) {

    public SplitwiseProperties {
        jwt = jwt == null ? new Jwt(null, null, null, null) : jwt;
        security = security == null ? new Security(null) : security;
    }

    public record Jwt(String secret, Duration accessTtl, Duration refreshTtl, String issuer) {

        public Jwt {
            accessTtl = accessTtl == null ? Duration.ofMinutes(15) : accessTtl;
            refreshTtl = refreshTtl == null ? Duration.ofDays(30) : refreshTtl;
            issuer = issuer == null ? "splitwise" : issuer;
        }
    }

    public record Security(Integer bcryptStrength) {

        public Security {
            bcryptStrength = bcryptStrength == null ? 10 : bcryptStrength;
        }
    }
}
