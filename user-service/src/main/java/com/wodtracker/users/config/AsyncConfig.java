package com.wodtracker.users.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** Enables {@code @Async} (welcome e-mail). Uses Spring Boot's auto-configured {@code applicationTaskExecutor}. */
@Configuration(proxyBeanMethods = false)
@EnableAsync
public class AsyncConfig {
}
