package com.wodtracker.users.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the e-mails sent by the service.
 *
 * @param from   sender address ({@code MAIL_FROM})
 * @param appUrl public URL of the application, linked from the e-mails
 */
@ConfigurationProperties(prefix = "app.mail")
public record NotificationProperties(String from, String appUrl) {
}
