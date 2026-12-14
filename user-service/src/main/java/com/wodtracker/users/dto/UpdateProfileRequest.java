package com.wodtracker.users.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Profile changes allowed to the owner. The e-mail cannot be modified. */
public record UpdateProfileRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
        String name,

        @Positive(message = "El peso debe ser mayor que 0")
        @DecimalMax(value = "500", message = "El peso no puede superar 500 kg")
        Double weight,

        @Positive(message = "La altura debe ser mayor que 0")
        @DecimalMax(value = "300", message = "La altura no puede superar 300 cm")
        Double height) {
}
