package com.wodtracker.users.config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Signing settings for the access tokens. The service refuses to start without a secret of at least
 * {@value #MIN_SECRET_BYTES} bytes, the minimum key size for HS256.
 *
 * @param secret            shared HS256 secret ({@code JWT_SECRET}), also used by wod-service
 * @param expirationMinutes token lifetime ({@code JWT_EXPIRATION_MINUTES})
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, long expirationMinutes) {

    public static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException(
                    "JWT_SECRET es obligatorio y debe tener al menos " + MIN_SECRET_BYTES + " bytes");
        }
        if (expirationMinutes <= 0) {
            throw new IllegalArgumentException("JWT_EXPIRATION_MINUTES debe ser mayor que 0");
        }
    }

    public Duration expiration() {
        return Duration.ofMinutes(expirationMinutes);
    }
}
