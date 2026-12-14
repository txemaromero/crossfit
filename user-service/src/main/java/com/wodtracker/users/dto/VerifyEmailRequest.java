package com.wodtracker.users.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Token of the link of the verification e-mail. */
public record VerifyEmailRequest(
        @NotBlank(message = "Falta el código del enlace")
        @Size(max = 128, message = "El código del enlace no es válido")
        String token) {
}
