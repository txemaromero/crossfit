package com.wodtracker.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import com.wodtracker.users.dto.CreateUserRequest;
import com.wodtracker.users.dto.PageResponse;
import com.wodtracker.users.dto.UpdateUserRequest;
import com.wodtracker.users.dto.UserResponse;
import com.wodtracker.users.exception.BadRequestException;
import com.wodtracker.users.exception.ConflictException;
import com.wodtracker.users.exception.NotFoundException;
import com.wodtracker.users.exception.UpstreamServiceException;
import com.wodtracker.users.mapper.UserMapper;
import com.wodtracker.users.repository.UserRepository;
import com.wodtracker.users.support.UserFixtures;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserAdminServiceTest {

    private static final Long ADMIN_ID = 1L;

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private WodServiceClient wodServiceClient;

    private UserAdminService service;

    @BeforeEach
    void setUp() {
        service = new UserAdminService(userRepository, passwordEncoder, new UserMapper(), wodServiceClient);
    }

    @Test
    void listWithoutQueryReturnsAllUsersPaged() {
        Pageable pageable = PageRequest.of(0, 2, Sort.by("name"));
        when(userRepository.findAll(pageable)).thenReturn(new PageImpl<>(
                List.of(UserFixtures.user(1L, "a@box.es", Role.ADMIN), UserFixtures.user(2L, "b@box.es", Role.USER)),
                pageable, 3));

        PageResponse<UserResponse> page = service.list("  ", pageable);

        assertThat(page.content()).extracting(UserResponse::id).containsExactly(1L, 2L);
        assertThat(page.totalElements()).isEqualTo(3);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.first()).isTrue();
        assertThat(page.last()).isFalse();
    }

    @Test
    void listWithQuerySearchesEscapingLikeWildcards() {
        Pageable pageable = PageRequest.of(0, 20);
        when(userRepository.search("50\\%\\_a\\\\b", pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        assertThat(service.list(" 50%_a\\b ", pageable).content()).isEmpty();
    }

    @Test
    void listRejectsSortingByForbiddenField() {
        Pageable pageable = PageRequest.of(0, 20, Sort.by("password"));

        assertThatThrownBy(() -> service.list(null, pageable))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("password");
    }

    @Test
    void getMissingUserFails() {
        when(userRepository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(7L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void getReturnsUser() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(UserFixtures.user(2L, "b@box.es", Role.USER)));

        assertThat(service.get(2L).email()).isEqualTo("b@box.es");
    }

    @Test
    void createStoresUserWithChosenRole() {
        when(userRepository.existsByEmail("coach@box.es")).thenReturn(false);
        when(passwordEncoder.encode("coach1234")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(8L);
            return saved;
        });

        UserResponse created = service.create(
                new CreateUserRequest("Coach@Box.es", "coach1234", "Coach", null, null, Role.ADMIN));

        assertThat(created).isEqualTo(new UserResponse(8L, "coach@box.es", "Coach", null, null, Role.ADMIN, true));
    }

    @Test
    void createRejectsDuplicatedEmail() {
        when(userRepository.existsByEmail("coach@box.es")).thenReturn(true);

        assertThatThrownBy(() -> service.create(
                new CreateUserRequest("coach@box.es", "coach1234", "Coach", null, null, Role.USER)))
                .isInstanceOf(ConflictException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateChangesDataAndRole() {
        User user = UserFixtures.user(2L, "b@box.es", Role.USER);
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));

        UserResponse updated = service.update(2L, new UpdateUserRequest("Nuevo", 80.0, 180.0, Role.ADMIN), ADMIN_ID);

        assertThat(updated.role()).isEqualTo(Role.ADMIN);
        assertThat(updated.name()).isEqualTo("Nuevo");
        assertThat(updated.weight()).isEqualTo(80.0);
    }

    @Test
    void updateCannotRemoveOwnAdminRole() {
        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(UserFixtures.user(ADMIN_ID, "admin@box.es", Role.ADMIN)));

        assertThatThrownBy(() -> service.update(ADMIN_ID, new UpdateUserRequest("Yo", null, null, Role.USER),
                ADMIN_ID))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("ti mismo");
    }

    @Test
    void updateCannotDemoteLastAdmin() {
        User otherAdmin = UserFixtures.user(4L, "otro@box.es", Role.ADMIN);
        when(userRepository.findById(4L)).thenReturn(Optional.of(otherAdmin));
        when(userRepository.countByRole(Role.ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> service.update(4L, new UpdateUserRequest("Otro", null, null, Role.USER), ADMIN_ID))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("al menos un administrador");
        assertThat(otherAdmin.getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    void updateDemotesAdminWhenOthersRemain() {
        User otherAdmin = UserFixtures.user(4L, "otro@box.es", Role.ADMIN);
        when(userRepository.findById(4L)).thenReturn(Optional.of(otherAdmin));
        when(userRepository.countByRole(Role.ADMIN)).thenReturn(2L);

        assertThat(service.update(4L, new UpdateUserRequest("Otro", null, null, Role.USER), ADMIN_ID).role())
                .isEqualTo(Role.USER);
    }

    @Test
    void deleteRemovesUserThenTheirTrainingData() {
        User user = UserFixtures.user(2L, "b@box.es", Role.USER);
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));

        service.delete(2L, ADMIN_ID, "admin-token");

        InOrder order = inOrder(userRepository, wodServiceClient);
        order.verify(userRepository).delete(user);
        order.verify(userRepository).flush();
        order.verify(wodServiceClient).deleteUserData(2L, "admin-token");
    }

    @Test
    void deletePropagatesWodServiceFailureSoTheTransactionRollsBack() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(UserFixtures.user(2L, "b@box.es", Role.USER)));
        doThrow(new UpstreamServiceException("fallo", null)).when(wodServiceClient).deleteUserData(2L, "tok");

        assertThatThrownBy(() -> service.delete(2L, ADMIN_ID, "tok")).isInstanceOf(UpstreamServiceException.class);
    }

    @Test
    void deleteCannotRemoveOwnAccount() {
        assertThatThrownBy(() -> service.delete(ADMIN_ID, ADMIN_ID, "tok"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("tu propia cuenta");
        verify(userRepository, never()).delete(any());
        verify(wodServiceClient, never()).deleteUserData(anyLong(), anyString());
    }

    @Test
    void deleteCannotRemoveLastAdmin() {
        when(userRepository.findById(4L)).thenReturn(Optional.of(UserFixtures.user(4L, "otro@box.es", Role.ADMIN)));
        when(userRepository.countByRole(Role.ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> service.delete(4L, ADMIN_ID, "tok")).isInstanceOf(ConflictException.class);
        verify(userRepository, never()).delete(any());
    }

    @Test
    void deleteMissingUserFails() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(9L, ADMIN_ID, "tok")).isInstanceOf(NotFoundException.class);
        verify(wodServiceClient, never()).deleteUserData(anyLong(), anyString());
    }
}
