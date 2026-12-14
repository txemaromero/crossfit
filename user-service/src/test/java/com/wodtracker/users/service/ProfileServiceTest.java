package com.wodtracker.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import com.wodtracker.users.dto.ChangePasswordRequest;
import com.wodtracker.users.dto.UpdateProfileRequest;
import com.wodtracker.users.dto.UserResponse;
import com.wodtracker.users.exception.BadRequestException;
import com.wodtracker.users.exception.NotFoundException;
import com.wodtracker.users.mapper.UserMapper;
import com.wodtracker.users.repository.UserRepository;
import com.wodtracker.users.support.UserFixtures;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    private ProfileService profileService;
    private User user;

    @BeforeEach
    void setUp() {
        profileService = new ProfileService(userRepository, passwordEncoder, new UserMapper());
        user = UserFixtures.user(5L, "ana@box.es", Role.USER);
    }

    @Test
    void getProfileReturnsOwnData() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));

        assertThat(profileService.getProfile(5L).email()).isEqualTo("ana@box.es");
    }

    @Test
    void getProfileOfMissingUserFails() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.getProfile(99L))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void updateProfileChangesNameWeightAndHeightButNotEmail() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));

        UserResponse response = profileService.updateProfile(5L, new UpdateProfileRequest(" Ana María ", 61.0, null));

        assertThat(response.name()).isEqualTo("Ana María");
        assertThat(response.weight()).isEqualTo(61.0);
        assertThat(response.height()).isNull();
        assertThat(response.email()).isEqualTo("ana@box.es");
    }

    @Test
    void changePasswordStoresNewHash() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("actual123", "$2a$10$hash")).thenReturn(true);
        when(passwordEncoder.matches("nueva1234", "$2a$10$hash")).thenReturn(false);
        when(passwordEncoder.encode("nueva1234")).thenReturn("new-hash");

        profileService.changePassword(5L, new ChangePasswordRequest("actual123", "nueva1234"));

        assertThat(user.getPassword()).isEqualTo("new-hash");
    }

    @Test
    void changePasswordRejectsWrongCurrentPassword() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("mala", "$2a$10$hash")).thenReturn(false);

        assertThatThrownBy(() -> profileService.changePassword(5L, new ChangePasswordRequest("mala", "nueva1234")))
                .isInstanceOfSatisfying(BadRequestException.class, ex -> assertThat(ex.getErrors())
                        .containsEntry("currentPassword", "La contraseña actual no es correcta"));
        assertThat(user.getPassword()).isEqualTo("$2a$10$hash");
    }

    @Test
    void changePasswordRejectsSamePassword() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("actual123", "$2a$10$hash")).thenReturn(true);

        assertThatThrownBy(() -> profileService.changePassword(5L, new ChangePasswordRequest("actual123", "actual123")))
                .isInstanceOfSatisfying(BadRequestException.class,
                        ex -> assertThat(ex.getErrors()).containsKey("newPassword"));
    }
}
