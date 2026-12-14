package com.wodtracker.users.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Runs against the Flyway schema on H2 in PostgreSQL mode (no Hibernate-generated DDL). */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        userRepository.save(user("ana.garcia@box.es", "Ana García", Role.USER));
        userRepository.save(user("luis@box.es", "Luis 100%", Role.ADMIN));
        userRepository.save(user("marta_r@box.es", "Marta", Role.USER));
    }

    @Test
    void searchMatchesNameOrEmailIgnoringCase() {
        var page = userRepository.search("ANA", PageRequest.of(0, 10, Sort.by("name")));

        assertThat(page.getContent()).extracting(User::getEmail).containsExactly("ana.garcia@box.es");
    }

    @Test
    void searchTreatsEscapedWildcardsLiterally() {
        assertThat(userRepository.search("100\\%", PageRequest.of(0, 10)).getContent())
                .extracting(User::getName).containsExactly("Luis 100%");
        assertThat(userRepository.search("a\\_r", PageRequest.of(0, 10)).getContent())
                .extracting(User::getEmail).containsExactly("marta_r@box.es");
        assertThat(userRepository.search("\\_", PageRequest.of(0, 10)).getContent()).hasSize(1);
    }

    @Test
    void countsAndChecksRoles() {
        assertThat(userRepository.countByRole(Role.ADMIN)).isEqualTo(1);
        assertThat(userRepository.existsByRole(Role.ADMIN)).isTrue();
        assertThat(userRepository.existsByEmail("luis@box.es")).isTrue();
        assertThat(userRepository.findByEmail("marta_r@box.es")).isPresent();
    }

    private static User user(String email, String name, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setPassword("$2a$10$hash");
        user.setName(name);
        user.setRole(role);
        return user;
    }
}
