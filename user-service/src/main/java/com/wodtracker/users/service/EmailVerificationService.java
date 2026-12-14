package com.wodtracker.users.service;

import com.wodtracker.users.config.VerificationProperties;
import com.wodtracker.users.domain.User;
import com.wodtracker.users.exception.InvalidVerificationLinkException;
import com.wodtracker.users.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * E-mail verification of sign-ups (D-50). The link token is random (256 bits), travels only in the e-mail and is
 * stored as its SHA-256 hash with an expiry. Opening the link verifies the account and consumes the token; a new link
 * replaces the previous one.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;

    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final VerificationProperties properties;
    private final Clock clock;

    /** Gives the user a new pending link and returns its token, which only the e-mail carries. */
    public String newLink(User user) {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        user.setVerificationTokenHash(hash(token));
        user.setVerificationExpiresAt(LocalDateTime.now(clock).plus(properties.expiration()));
        return token;
    }

    /** Verifies the account of the link. Unknown, used and expired links get the same error. */
    @Transactional
    public void verify(String token) {
        User user = userRepository.findByVerificationTokenHash(hash(token.trim()))
                .orElseThrow(InvalidVerificationLinkException::new);
        if (!LocalDateTime.now(clock).isBefore(user.getVerificationExpiresAt())) {
            log.info("Expired verification link for user {}", user.getId());
            throw new InvalidVerificationLinkException();
        }
        user.setEmailVerified(true);
        user.setVerificationTokenHash(null);
        user.setVerificationExpiresAt(null);
        log.info("User {} verified their e-mail", user.getId());
    }

    /**
     * Sends a new link when the e-mail belongs to an account still waiting for verification. Otherwise it does
     * nothing, and the caller answers the same: the response never reveals which e-mails have an account.
     */
    @Transactional
    public void resend(String email) {
        userRepository.findByEmail(User.normalizeEmail(email))
                .filter(user -> !user.isEmailVerified())
                .ifPresent(user -> {
                    String token = newLink(user);
                    eventPublisher.publishEvent(
                            new VerificationLinkResentEvent(user.getId(), user.getEmail(), user.getName(), token));
                    log.info("New verification link for user {}", user.getId());
                });
    }

    static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
