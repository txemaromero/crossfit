package com.wodtracker.users.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Single source of the current time, in the application time zone ({@code APP_TIMEZONE}). */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

    @Bean
    public Clock clock(@Value("${app.timezone:Europe/Madrid}") String timezone) {
        return Clock.system(ZoneId.of(timezone));
    }
}
