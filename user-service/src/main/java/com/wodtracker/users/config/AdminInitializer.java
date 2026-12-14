package com.wodtracker.users.config;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import com.wodtracker.users.repository.UserRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Guarantees an administrator at start-up. When none exists, the account defined by {@code ADMIN_EMAIL},
 * {@code ADMIN_PASSWORD} and {@code ADMIN_NAME} is created (password hashed now, never stored in the code). If a
 * regular user already has that e-mail, they are promoted instead and keep their password.
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {

    static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminProperties properties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }
        if (!StringUtils.hasText(properties.email()) || !StringUtils.hasText(properties.password())) {
            log.warn("There is no administrator and ADMIN_EMAIL / ADMIN_PASSWORD are not set: "
                    + "the administration features will be unavailable");
            return;
        }
        String email = User.normalizeEmail(properties.email());
        Optional<User> existing = userRepository.findByEmail(email);
        if (existing.isPresent()) {
            existing.get().setRole(Role.ADMIN);
            existing.get().setEmailVerified(true);
            log.info("Existing user {} promoted to initial administrator", existing.get().getId());
            return;
        }
        if (properties.password().length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    "ADMIN_PASSWORD debe tener al menos " + MIN_PASSWORD_LENGTH + " caracteres");
        }
        User admin = new User();
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(properties.password()));
        admin.setName(StringUtils.hasText(properties.name()) ? properties.name().trim() : "Administrador");
        admin.setRole(Role.ADMIN);
        admin.setEmailVerified(true);
        userRepository.save(admin);
        log.info("Initial administrator created with id {}", admin.getId());
    }
}
