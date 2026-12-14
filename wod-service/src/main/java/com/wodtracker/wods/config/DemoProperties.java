package com.wodtracker.wods.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code demo} profile settings.
 *
 * @param userId id of the demo athlete created by user-service ({@code DEMO_USER_ID})
 */
@ConfigurationProperties(prefix = "app.demo")
public record DemoProperties(Long userId) {
}
