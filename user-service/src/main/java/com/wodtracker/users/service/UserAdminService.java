package com.wodtracker.users.service;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import com.wodtracker.users.dto.CreateUserRequest;
import com.wodtracker.users.dto.PageResponse;
import com.wodtracker.users.dto.UpdateUserRequest;
import com.wodtracker.users.dto.UserResponse;
import com.wodtracker.users.exception.BadRequestException;
import com.wodtracker.users.exception.ConflictException;
import com.wodtracker.users.exception.NotFoundException;
import com.wodtracker.users.mapper.UserMapper;
import com.wodtracker.users.repository.UserRepository;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** User management by administrators (RF-14, RF-15, HU-13). */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserAdminService {

    static final Set<String> SORTABLE_FIELDS = Set.of("id", "name", "email", "role");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final WodServiceClient wodServiceClient;

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(String query, Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new BadRequestException("No se puede ordenar por '" + order.getProperty()
                        + "'. Campos permitidos: id, name, email, role");
            }
        }
        Page<User> users = StringUtils.hasText(query)
                ? userRepository.search(escapeLike(query.trim()), pageable)
                : userRepository.findAll(pageable);
        return PageResponse.of(users, userMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return userMapper.toResponse(findUser(id));
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String email = User.normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Ya existe una cuenta con el email " + email);
        }
        User user = userRepository.save(
                userMapper.fromAdminCreation(request, passwordEncoder.encode(request.password())));
        log.info("User {} created by an administrator with role {}", user.getId(), user.getRole());
        return userMapper.toResponse(user);
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request, Long currentAdminId) {
        User user = findUser(id);
        if (user.isAdmin() && request.role() != Role.ADMIN) {
            if (user.getId().equals(currentAdminId)) {
                throw new ConflictException("No puedes quitarte a ti mismo el rol de administrador");
            }
            ensureNotLastAdmin();
        }
        Role previousRole = user.getRole();
        userMapper.applyAdminUpdate(request, user);
        if (previousRole != user.getRole()) {
            log.info("Role of user {} changed from {} to {}", id, previousRole, user.getRole());
        }
        return userMapper.toResponse(user);
    }

    /**
     * Deletes the user and, through the internal API of wod-service, all their training data. The local delete is
     * flushed first and the transaction rolls back if wod-service fails, so the user is never removed without
     * their data being removed too.
     *
     * @param adminToken access token of the administrator, forwarded to wod-service
     */
    @Transactional
    public void delete(Long id, Long currentAdminId, String adminToken) {
        if (id.equals(currentAdminId)) {
            throw new ConflictException("No puedes eliminar tu propia cuenta");
        }
        User user = findUser(id);
        if (user.isAdmin()) {
            ensureNotLastAdmin();
        }
        userRepository.delete(user);
        userRepository.flush();
        wodServiceClient.deleteUserData(id, adminToken);
        log.info("User {} and their training data deleted", id);
    }

    private void ensureNotLastAdmin() {
        if (userRepository.countByRole(Role.ADMIN) <= 1) {
            throw new ConflictException("El sistema debe tener al menos un administrador");
        }
    }

    private User findUser(Long id) {
        return userRepository.findById(id).orElseThrow(() -> NotFoundException.user(id));
    }

    /** Makes {@code %}, {@code _} and the escape character itself match literally in the LIKE search. */
    static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
