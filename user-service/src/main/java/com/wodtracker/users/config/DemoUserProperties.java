package com.wodtracker.users.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Demo athlete created by the {@code demo} profile.
 *
 * @param expectedId id the athlete gets on a clean install; wod-service links its demo results and PRs to it
 */
@ConfigurationProperties(prefix = "app.demo")
public record DemoUserProperties(String email, String password, String name, Long expectedId) {
}
