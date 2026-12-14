package com.wodtracker.users.repository;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<User> findByVerificationTokenHash(String verificationTokenHash);

    boolean existsByRole(Role role);

    long countByRole(Role role);

    /**
     * Case-insensitive search by name or e-mail. {@code query} must already escape {@code %}, {@code _} and
     * {@code \} with a backslash to match them literally.
     */
    @Query("""
            select u from User u
            where lower(u.name) like lower(concat('%', :query, '%')) escape '\\'
               or lower(u.email) like lower(concat('%', :query, '%')) escape '\\'
            """)
    Page<User> search(@Param("query") String query, Pageable pageable);
}
