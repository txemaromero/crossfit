package com.wodtracker.users.security;

/** Custom claims of the access token, shared by contract with wod-service. {@code sub} holds the user id. */
public final class TokenClaims {

    public static final String EMAIL = "email";
    public static final String NAME = "name";
    public static final String ROLE = "role";
    public static final String ROLE_AUTHORITY_PREFIX = "ROLE_";

    private TokenClaims() {
    }
}
