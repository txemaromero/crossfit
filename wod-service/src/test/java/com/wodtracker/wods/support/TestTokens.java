package com.wodtracker.wods.support;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Real HS256 tokens, signed like user-service does, for the integration tests. */
public final class TestTokens {

    /** Same value as {@code app.jwt.secret} in {@code src/test/resources/config/application.yml}. */
    public static final String SECRET = "test-only-secret-0123456789abcdef0123456789abcdef";

    private static final JwtEncoder ENCODER = new NimbusJwtEncoder(new ImmutableSecret<>(
            new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256")));

    private TestTokens() {
    }

    public static String user(long id) {
        return bearer(id, "USER");
    }

    public static String admin(long id) {
        return bearer(id, "ADMIN");
    }

    private static String bearer(long id, String role) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(id))
                .issuedAt(now)
                .expiresAt(now.plus(1, ChronoUnit.HOURS))
                .claim("email", "user" + id + "@test.local")
                .claim("name", "Usuario " + id)
                .claim("role", role)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        return "Bearer " + ENCODER.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
