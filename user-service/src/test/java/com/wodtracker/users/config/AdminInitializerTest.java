package com.wodtracker.users.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import com.wodtracker.users.repository.UserRepository;
import com.wodtracker.users.support.UserFixtures;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AdminInitializerTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    private void run(AdminProperties properties) {
        new AdminInitializer(userRepository, passwordEncoder, properties).run(new DefaultApplicationArguments());
    }

    @Test
    void doesNothingWhenAnAdminExists() {
        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(true);

        run(new AdminProperties("admin@box.es", "Admin1234!", "Admin"));

        verify(userRepository, never()).save(any());
    }

    @Test
    void createsAdminWithHashedPassword() {
        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(false);
        when(userRepository.findByEmail("admin@box.es")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Admin1234!")).thenReturn("hashed");

        run(new AdminProperties(" Admin@Box.es ", "Admin1234!", " Jefa "));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("admin@box.es");
        assertThat(captor.getValue().getPassword()).isEqualTo("hashed");
        assertThat(captor.getValue().getName()).isEqualTo("Jefa");
        assertThat(captor.getValue().getRole()).isEqualTo(Role.ADMIN);
        assertThat(captor.getValue().isEmailVerified()).isTrue();
    }

    @Test
    void usesDefaultNameWhenNotConfigured() {
        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(false);
        when(userRepository.findByEmail("admin@box.es")).thenReturn(Optional.empty());

        run(new AdminProperties("admin@box.es", "Admin1234!", ""));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("Administrador");
    }

    @Test
    void promotesExistingUserWithThatEmail() {
        User existing = UserFixtures.user(3L, "admin@box.es", Role.USER);
        existing.setEmailVerified(false);
        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(false);
        when(userRepository.findByEmail("admin@box.es")).thenReturn(Optional.of(existing));

        run(new AdminProperties("admin@box.es", "Admin1234!", "Admin"));

        assertThat(existing.getRole()).isEqualTo(Role.ADMIN);
        assertThat(existing.isEmailVerified()).isTrue();
        assertThat(existing.getPassword()).isEqualTo("$2a$10$hash");
        verify(userRepository, never()).save(any());
    }

    @Test
    void skipsWhenCredentialsAreNotConfigured() {
        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(false);

        run(new AdminProperties("", "", "Admin"));

        verify(userRepository, never()).save(any());
    }

    @Test
    void failsWithTooShortPassword() {
        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(false);
        when(userRepository.findByEmail("admin@box.es")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> run(new AdminProperties("admin@box.es", "corta", "Admin")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_PASSWORD");
    }
}
