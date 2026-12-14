package com.wodtracker.users.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import com.wodtracker.users.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class DemoUserInitializerTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    private void run(DemoUserProperties properties) {
        new DemoUserInitializer(userRepository, passwordEncoder, properties).run(new DefaultApplicationArguments());
    }

    @ParameterizedTest
    @ValueSource(longs = {2L, 5L})
    void createsDemoAthlete(long assignedId) {
        when(userRepository.existsByEmail("atleta@box.es")).thenReturn(false);
        when(passwordEncoder.encode("Atleta1234!")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(assignedId);
            return saved;
        });

        run(new DemoUserProperties("Atleta@Box.es", "Atleta1234!", "Atleta Demo", 2L));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("atleta@box.es");
        assertThat(captor.getValue().getPassword()).isEqualTo("hashed");
        assertThat(captor.getValue().getRole()).isEqualTo(Role.USER);
        assertThat(captor.getValue().isEmailVerified()).isTrue();
    }

    @Test
    void doesNothingWhenAthleteExists() {
        when(userRepository.existsByEmail("atleta@box.es")).thenReturn(true);

        run(new DemoUserProperties("atleta@box.es", "Atleta1234!", "Atleta Demo", 2L));

        verify(userRepository, never()).save(any());
    }

    @Test
    void skipsWithoutPassword() {
        run(new DemoUserProperties("atleta@box.es", "", "Atleta Demo", 2L));

        verify(userRepository, never()).save(any());
    }
}
