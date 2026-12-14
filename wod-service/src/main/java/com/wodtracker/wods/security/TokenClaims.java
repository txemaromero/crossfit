package com.wodtracker.wods.security;

/** Claims of the access tokens issued by user-service. {@code sub} holds the user id. */
public final class TokenClaims {

    public static final String ROLE = "role";
    public static final String ROLE_AUTHORITY_PREFIX = "ROLE_";
    public static final String ADMIN_ROLE = "ADMIN";

    private TokenClaims() {
    }
}
