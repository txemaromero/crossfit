package com.wodtracker.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.wodtracker.users.config.VerificationProperties;
import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import com.wodtracker.users.exception.InvalidVerificationLinkException;
import com.wodtracker.users.repository.UserRepository;
import com.wodtracker.users.support.UserFixtures;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");
    private static final Instant NOW = Instant.parse("2026-12-14T09:00:00Z");
    private static final LocalDateTime LOCAL_NOW = LocalDateTime.ofInstant(NOW, MADRID);

    @Mock
    private UserRepository userRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private EmailVerificationService service;

    @BeforeEach
    void setUp() {
        service = new EmailVerificationService(userRepository, eventPublisher, new VerificationProperties(24),
                Clock.fixed(NOW, MADRID));
    }

    private static User unverified() {
        User user = UserFixtures.user(7L, "ana@box.es", Role.USER);
        user.setEmailVerified(false);
        return user;
    }

    @Test
    void newLinkStoresOnlyTheHashOfARandomTokenWithItsExpiry() {
        User user = unverified();

        String token = service.newLink(user);
        String other = service.newLink(unverified());

        assertThat(token).matches("[A-Za-z0-9_-]{43}").isNotEqualTo(other);
        assertThat(user.getVerificationTokenHash())
                .isEqualTo(EmailVerificationService.hash(token))
                .doesNotContain(token)
                .hasSize(64);
        assertThat(user.getVerificationExpiresAt()).isEqualTo(LOCAL_NOW.plusHours(24));
    }

    @Test
    void verifyMarksTheAccountAndConsumesTheLink() {
        User user = unverified();
        String token = service.newLink(user);
        when(userRepository.findByVerificationTokenHash(EmailVerificationService.hash(token)))
                .thenReturn(Optional.of(user));

        service.verify(" " + token + " ");

        assertThat(user.isEmailVerified()).isTrue();
        assertThat(user.getVerificationTokenHash()).isNull();
        assertThat(user.getVerificationExpiresAt()).isNull();
    }

    @Test
    void unknownOrUsedLinkIsRejected() {
        when(userRepository.findByVerificationTokenHash(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.verify("no-existe"))
                .isInstanceOf(InvalidVerificationLinkException.class)
                .extracting("code").isEqualTo("INVALID_VERIFICATION_LINK");
    }

    @Test
    void expiredLinkIsRejectedAndTheAccountStaysUnverified() {
        User user = unverified();
        String token = service.newLink(user);
        user.setVerificationExpiresAt(LOCAL_NOW);
        when(userRepository.findByVerificationTokenHash(EmailVerificationService.hash(token)))
                .thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.verify(token)).isInstanceOf(InvalidVerificationLinkException.class);
        assertThat(user.isEmailVerified()).isFalse();
    }

    @Test
    void resendReplacesTheLinkOfAnUnverifiedAccountAndPublishesItsToken() {
        User user = unverified();
        String first = service.newLink(user);
        String firstHash = user.getVerificationTokenHash();
        when(userRepository.findByEmail("ana@box.es")).thenReturn(Optional.of(user));

        service.resend("  ANA@box.es ");

        assertThat(user.getVerificationTokenHash()).isNotEqualTo(firstHash);
        verify(eventPublisher).publishEvent(argThat((Object event) ->
                event instanceof VerificationLinkResentEvent resent
                        && resent.userId().equals(7L)
                        && !resent.verificationToken().equals(first)
                        && EmailVerificationService.hash(resent.verificationToken())
                        .equals(user.getVerificationTokenHash())));
    }

    @Test
    void resendDoesNothingForVerifiedOrUnknownAccounts() {
        when(userRepository.findByEmail("ana@box.es")).thenReturn(Optional.of(UserFixtures.user(7L, "ana@box.es",
                Role.USER)));
        when(userRepository.findByEmail("nadie@box.es")).thenReturn(Optional.empty());

        service.resend("ana@box.es");
        service.resend("nadie@box.es");

        verify(eventPublisher, never()).publishEvent(any());
    }
}
