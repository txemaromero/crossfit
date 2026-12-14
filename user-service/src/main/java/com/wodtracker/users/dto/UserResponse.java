package com.wodtracker.users.dto;

import com.wodtracker.users.domain.Role;

/** Public data of a user. {@code emailVerified} is false for a sign-up whose e-mail is not confirmed yet. */
public record UserResponse(Long id, String email, String name, Double weight, Double height, Role role,
                           boolean emailVerified) {
}
