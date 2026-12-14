package com.wodtracker.users.security;

import org.springframework.security.oauth2.jwt.Jwt;

/** Reads the authenticated user from the validated access token. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Long id(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
