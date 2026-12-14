package com.wodtracker.wods.security;

import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Caller of a request, taken from the validated access token.
 *
 * @param id    user id ({@code sub})
 * @param admin whether the token carries the {@code ADMIN} role
 */
public record AuthenticatedUser(Long id, boolean admin) {

    public static AuthenticatedUser from(Jwt jwt) {
        return new AuthenticatedUser(Long.valueOf(jwt.getSubject()),
                TokenClaims.ADMIN_ROLE.equals(jwt.getClaimAsString(TokenClaims.ROLE)));
    }
}
