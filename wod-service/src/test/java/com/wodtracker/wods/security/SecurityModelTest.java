package com.wodtracker.wods.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.wodtracker.wods.config.JwtProperties;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class SecurityModelTest {

    @Test
    void authenticatedUserComesFromSubjectAndRole() {
        assertThat(AuthenticatedUser.from(jwt("7", "ADMIN"))).isEqualTo(new AuthenticatedUser(7L, true));
        assertThat(AuthenticatedUser.from(jwt("8", "USER"))).isEqualTo(new AuthenticatedUser(8L, false));
    }

    @Test
    void jwtSecretMustHaveAtLeast32Bytes() {
        assertThat(new JwtProperties("0123456789abcdef0123456789abcdef").secret()).hasSize(32);
        assertThatThrownBy(() -> new JwtProperties("demasiado-corto"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("JWT_SECRET");
        assertThatThrownBy(() -> new JwtProperties(null)).isInstanceOf(IllegalArgumentException.class);
    }

    private static Jwt jwt(String subject, String role) {
        return Jwt.withTokenValue("token").header("alg", "HS256").subject(subject).claim("role", role)
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
    }
}
