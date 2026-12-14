package com.wodtracker.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import com.wodtracker.users.dto.LoginRequest;
import com.wodtracker.users.dto.LoginResponse;
import com.wodtracker.users.dto.RegisterRequest;
import com.wodtracker.users.dto.UserResponse;
import com.wodtracker.users.exception.ConflictException;
import com.wodtracker.users.exception.EmailNotVerifiedException;
import com.wodtracker.users.exception.InvalidCredentialsException;
import com.wodtracker.users.mapper.UserMapper;
import com.wodtracker.users.repository.UserRepository;
import com.wodtracker.users.security.JwtTokenService;
import com.wodtracker.users.security.JwtTokenService.IssuedToken;
import com.wodtracker.users.support.UserFixtures;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtTokenService jwtTokenService;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private EmailVerificationService emailVerificationService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, jwtTokenService, new UserMapper(),
                eventPublisher, emailVerificationService);
    }

    @Test
    void registerStoresUnverifiedUserWithHashedPasswordAndPublishesEventWithTheLinkToken() {
        when(userRepository.existsByEmail("ana@box.es")).thenReturn(false);
        when(passwordEncoder.encode("secreto123")).thenReturn("hashed");
        when(emailVerificationService.newLink(any(User.class))).thenReturn("link-token");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        UserResponse response = authService.register(
                new RegisterRequest("  Ana@Box.ES ", "secreto123", "  Ana  ", 60.5, 165.0));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("ana@box.es");
        assertThat(saved.getPassword()).isEqualTo("hashed");
        assertThat(saved.getName()).isEqualTo("Ana");
        assertThat(saved.getRole()).isEqualTo(Role.USER);
        assertThat(saved.isEmailVerified()).isFalse();
        verify(emailVerificationService).newLink(saved);
        assertThat(response).isEqualTo(new UserResponse(10L, "ana@box.es", "Ana", 60.5, 165.0, Role.USER, false));
        verify(eventPublisher).publishEvent(new UserRegisteredEvent(10L, "ana@box.es", "Ana", "link-token"));
    }

    @Test
    void registerRejectsDuplicatedEmail() {
        when(userRepository.existsByEmail("ana@box.es")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("ANA@box.es", "secreto123", "Ana", null, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("ana@box.es");
        verify(userRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void loginReturnsTokenAndProfile() {
        User user = UserFixtures.user(3L, "ana@box.es", Role.ADMIN);
        when(userRepository.findByEmail("ana@box.es")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secreto123", user.getPassword())).thenReturn(true);
        when(jwtTokenService.issue(user)).thenReturn(new IssuedToken("jwt-value", 28800));

        LoginResponse response = authService.login(new LoginRequest(" ANA@box.es", "secreto123"));

        assertThat(response.accessToken()).isEqualTo("jwt-value");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(28800);
        assertThat(response.user().id()).isEqualTo(3L);
        assertThat(response.user().role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void loginWithWrongPasswordFails() {
        User user = UserFixtures.user(3L, "ana@box.es", Role.USER);
        when(userRepository.findByEmail("ana@box.es")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("incorrecta", user.getPassword())).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana@box.es", "incorrecta")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Email o contraseña incorrectos");
        verify(jwtTokenService, never()).issue(any());
    }

    @Test
    void loginWithRightPasswordButUnverifiedEmailIsRefused() {
        User user = UserFixtures.user(3L, "ana@box.es", Role.USER);
        user.setEmailVerified(false);
        when(userRepository.findByEmail("ana@box.es")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secreto123", user.getPassword())).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana@box.es", "secreto123")))
                .isInstanceOf(EmailNotVerifiedException.class)
                .extracting("code").isEqualTo("EMAIL_NOT_VERIFIED");
        verify(jwtTokenService, never()).issue(any());
    }

    @Test
    void loginWithWrongPasswordOfAnUnverifiedAccountDoesNotRevealItsState() {
        User user = UserFixtures.user(3L, "ana@box.es", Role.USER);
        user.setEmailVerified(false);
        when(userRepository.findByEmail("ana@box.es")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("incorrecta", user.getPassword())).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana@box.es", "incorrecta")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginWithUnknownEmailFailsAfterSpendingAPasswordCheck() {
        when(userRepository.findByEmail("nadie@box.es")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("dummy-hash");

        assertThatThrownBy(() -> authService.login(new LoginRequest("nadie@box.es", "secreto123")))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(passwordEncoder).matches(eq("secreto123"), eq("dummy-hash"));
        verify(jwtTokenService, never()).issue(any());
    }
}
