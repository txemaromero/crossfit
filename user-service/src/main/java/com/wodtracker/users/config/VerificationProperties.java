package com.wodtracker.users.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the e-mail verification links.
 *
 * @param expirationHours validity of a link ({@code VERIFICATION_EXPIRATION_HOURS})
 */
@ConfigurationProperties(prefix = "app.verification")
public record VerificationProperties(long expirationHours) {

    public VerificationProperties {
        if (expirationHours <= 0) {
            throw new IllegalArgumentException("VERIFICATION_EXPIRATION_HOURS debe ser mayor que 0");
        }
    }

    public Duration expiration() {
        return Duration.ofHours(expirationHours);
    }
}
