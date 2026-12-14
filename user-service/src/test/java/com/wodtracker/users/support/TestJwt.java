package com.wodtracker.users.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.security.TokenClaims;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;

/** Authenticated requests for {@code @WebMvcTest}, equivalent to a token issued by the service. */
public final class TestJwt {

    public static final String TOKEN_VALUE = "test-token-value";

    private TestJwt() {
    }

    public static JwtRequestPostProcessor user(long id) {
        return as(id, Role.USER);
    }

    public static JwtRequestPostProcessor admin(long id) {
        return as(id, Role.ADMIN);
    }

    private static JwtRequestPostProcessor as(long id, Role role) {
        return jwt()
                .jwt(token -> token.tokenValue(TOKEN_VALUE)
                        .subject(String.valueOf(id))
                        .claim(TokenClaims.EMAIL, "user" + id + "@test.local")
                        .claim(TokenClaims.ROLE, role.name()))
                .authorities(new SimpleGrantedAuthority(TokenClaims.ROLE_AUTHORITY_PREFIX + role.name()));
    }
}
