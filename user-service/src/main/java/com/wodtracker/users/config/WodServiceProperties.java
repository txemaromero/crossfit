package com.wodtracker.users.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Location and timeouts of wod-service, called when an administrator deletes a user. */
@ConfigurationProperties(prefix = "app.wod-service")
public record WodServiceProperties(String url, Duration connectTimeout, Duration readTimeout) {
}
