package com.wodtracker.users.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Initial administrator created at start-up when the system has none ({@code ADMIN_EMAIL}, ...). */
@ConfigurationProperties(prefix = "app.admin")
public record AdminProperties(String email, String password, String name) {
}
