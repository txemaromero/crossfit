package com.wodtracker.wods.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.wodtracker.wods.security.TokenClaims;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;

/** Authenticated requests for {@code @WebMvcTest}, equivalent to a token issued by user-service. */
public final class TestJwt {

    private TestJwt() {
    }

    public static JwtRequestPostProcessor user(long id) {
        return as(id, "USER");
    }

    public static JwtRequestPostProcessor admin(long id) {
        return as(id, TokenClaims.ADMIN_ROLE);
    }

    private static JwtRequestPostProcessor as(long id, String role) {
        return jwt()
                .jwt(token -> token.subject(String.valueOf(id)).claim(TokenClaims.ROLE, role))
                .authorities(new SimpleGrantedAuthority(TokenClaims.ROLE_AUTHORITY_PREFIX + role));
    }
}
