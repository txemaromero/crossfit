package com.wodtracker.users.support;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;

public final class UserFixtures {

    private UserFixtures() {
    }

    public static User user(Long id, String email, Role role) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setPassword("$2a$10$hash");
        user.setName("Usuario " + id);
        user.setWeight(70.0);
        user.setHeight(175.0);
        user.setRole(role);
        user.setEmailVerified(true);
        return user;
    }
}
