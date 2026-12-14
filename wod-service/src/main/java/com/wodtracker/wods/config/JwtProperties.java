package com.wodtracker.wods.config;

import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Validation key of the access tokens issued by user-service. The service refuses to start without a secret of at
 * least {@value #MIN_SECRET_BYTES} bytes, the minimum key size for HS256.
 *
 * @param secret shared HS256 secret ({@code JWT_SECRET})
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret) {

    public static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException(
                    "JWT_SECRET es obligatorio y debe tener al menos " + MIN_SECRET_BYTES + " bytes");
        }
    }
}
