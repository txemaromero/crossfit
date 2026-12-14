package com.wodtracker.users.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.wodtracker.users.config.JwtProperties;
import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import com.wodtracker.users.support.UserFixtures;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

class JwtTokenServiceTest {

    private static final String SECRET = "unit-test-secret-0123456789abcdef0123456789";

    private final JwtConfig jwtConfig = new JwtConfig();
    private final JwtProperties properties = new JwtProperties(SECRET, 480);
    private final JwtTokenService tokenService =
            new JwtTokenService(jwtConfig.jwtEncoder(properties), properties, Clock.systemUTC());

    @Test
    void issuedTokenCarriesIdentityAndRoleClaims() {
        User user = UserFixtures.user(42L, "ana@box.es", Role.ADMIN);

        JwtTokenService.IssuedToken token = tokenService.issue(user);
        Jwt jwt = jwtConfig.jwtDecoder(properties).decode(token.value());

        assertThat(token.expiresInSeconds()).isEqualTo(Duration.ofHours(8).toSeconds());
        assertThat(jwt.getSubject()).isEqualTo("42");
        assertThat(jwt.getClaimAsString(TokenClaims.EMAIL)).isEqualTo("ana@box.es");
        assertThat(jwt.getClaimAsString(TokenClaims.NAME)).isEqualTo("Usuario 42");
        assertThat(jwt.getClaimAsString(TokenClaims.ROLE)).isEqualTo("ADMIN");
        assertThat(jwt.getHeaders()).containsEntry("alg", "HS256");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(480));
        assertThat(CurrentUser.id(jwt)).isEqualTo(42L);
    }

    @Test
    void roleClaimBecomesSpringAuthority() {
        Jwt jwt = jwtConfig.jwtDecoder(properties)
                .decode(tokenService.issue(UserFixtures.user(1L, "a@box.es", Role.USER)).value());

        AbstractAuthenticationToken authentication = new SecurityConfig().jwtAuthenticationConverter().convert(jwt);

        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_USER");
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String token = tokenService.issue(UserFixtures.user(1L, "a@box.es", Role.USER)).value();
        JwtDecoder otherDecoder = jwtConfig.jwtDecoder(
                new JwtProperties("another-secret-0123456789abcdef0123456789", 480));

        assertThatThrownBy(() -> otherDecoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        Clock past = Clock.offset(Clock.systemUTC(), Duration.ofHours(-10));
        String token = new JwtTokenService(jwtConfig.jwtEncoder(properties), properties, past)
                .issue(UserFixtures.user(1L, "a@box.es", Role.USER)).value();

        assertThatThrownBy(() -> jwtConfig.jwtDecoder(properties).decode(token)).isInstanceOf(JwtException.class);
    }
}
