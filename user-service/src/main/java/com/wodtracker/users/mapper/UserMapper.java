package com.wodtracker.users.mapper;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.domain.User;
import com.wodtracker.users.dto.CreateUserRequest;
import com.wodtracker.users.dto.RegisterRequest;
import com.wodtracker.users.dto.UpdateProfileRequest;
import com.wodtracker.users.dto.UpdateUserRequest;
import com.wodtracker.users.dto.UserResponse;
import org.springframework.stereotype.Component;

/** Explicit mapping between {@link User} entities and the API DTOs. Passwords are never mapped out. */
@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(), user.getEmail(), user.getName(), user.getWeight(), user.getHeight(), user.getRole(),
                user.isEmailVerified());
    }

    public User fromRegistration(RegisterRequest request, String passwordHash) {
        return newUser(request.email(), passwordHash, request.name(), request.weight(), request.height(), Role.USER);
    }

    /** Accounts created by an administrator need no e-mail verification: the administrator vouches for them. */
    public User fromAdminCreation(CreateUserRequest request, String passwordHash) {
        User user = newUser(request.email(), passwordHash, request.name(), request.weight(), request.height(),
                request.role());
        user.setEmailVerified(true);
        return user;
    }

    public void applyProfile(UpdateProfileRequest request, User user) {
        user.setName(request.name().trim());
        user.setWeight(request.weight());
        user.setHeight(request.height());
    }

    public void applyAdminUpdate(UpdateUserRequest request, User user) {
        user.setName(request.name().trim());
        user.setWeight(request.weight());
        user.setHeight(request.height());
        user.setRole(request.role());
    }

    private User newUser(String email, String passwordHash, String name, Double weight, Double height, Role role) {
        User user = new User();
        user.setEmail(User.normalizeEmail(email));
        user.setPassword(passwordHash);
        user.setName(name.trim());
        user.setWeight(weight);
        user.setHeight(height);
        user.setRole(role);
        return user;
    }
}
