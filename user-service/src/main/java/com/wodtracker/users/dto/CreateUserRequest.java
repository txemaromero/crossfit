package com.wodtracker.users.dto;

import com.wodtracker.users.domain.Role;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** User creation by an administrator (RF-14), with an explicit role. */
public record CreateUserRequest(
        @NotBlank(message = "El email es obligatorio")
        @Email(regexp = ValidationPatterns.EMAIL, message = "El email no tiene un formato válido")
        @Size(max = 255, message = "El email no puede superar 255 caracteres")
        String email,

        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
        String password,

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
        String name,

        @Positive(message = "El peso debe ser mayor que 0")
        @DecimalMax(value = "500", message = "El peso no puede superar 500 kg")
        Double weight,

        @Positive(message = "La altura debe ser mayor que 0")
        @DecimalMax(value = "300", message = "La altura no puede superar 300 cm")
        Double height,

        @NotNull(message = "El rol es obligatorio")
        Role role) {
}
