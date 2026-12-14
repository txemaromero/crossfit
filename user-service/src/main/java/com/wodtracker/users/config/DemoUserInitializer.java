package com.wodtracker.users.config;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import com.wodtracker.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * {@code demo} profile: creates the demo athlete after the initial administrator, so that on a clean install it
 * gets the id {@code DEMO_USER_ID} that wod-service uses for the sample results and PRs.
 */
@Slf4j
@Component
@Profile("demo")
@Order(2)
@RequiredArgsConstructor
public class DemoUserInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final DemoUserProperties properties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(properties.email()) || !StringUtils.hasText(properties.password())) {
            log.warn("Profile demo is active but DEMO_USER_EMAIL / DEMO_USER_PASSWORD are not set: "
                    + "the demo athlete is not created");
            return;
        }
        String email = User.normalizeEmail(properties.email());
        if (userRepository.existsByEmail(email)) {
            return;
        }
        User athlete = new User();
        athlete.setEmail(email);
        athlete.setPassword(passwordEncoder.encode(properties.password()));
        athlete.setName(StringUtils.hasText(properties.name()) ? properties.name().trim() : "Atleta Demo");
        athlete.setWeight(78.0);
        athlete.setHeight(178.0);
        athlete.setRole(Role.USER);
        athlete.setEmailVerified(true);
        userRepository.save(athlete);
        if (properties.expectedId() != null && !properties.expectedId().equals(athlete.getId())) {
            log.warn("Demo athlete created with id {} but DEMO_USER_ID is {}: the demo results in wod-service "
                    + "belong to another id. Use a clean database or adjust DEMO_USER_ID", athlete.getId(),
                    properties.expectedId());
        } else {
            log.info("Demo athlete created with id {}", athlete.getId());
        }
    }
}
