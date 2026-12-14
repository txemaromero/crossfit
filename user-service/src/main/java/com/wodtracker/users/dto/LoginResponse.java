package com.wodtracker.users.dto;

/**
 * Successful authentication.
 *
 * @param accessToken signed JWT (HS256)
 * @param tokenType   always {@code Bearer}
 * @param expiresIn   token lifetime in seconds
 * @param user        authenticated user profile
 */
public record LoginResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {

    public static final String BEARER = "Bearer";
}
