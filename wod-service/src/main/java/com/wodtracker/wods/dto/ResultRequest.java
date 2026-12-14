package com.wodtracker.wods.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param result text in the canonical format of the WOD type ({@code mm:ss}, {@code R+r} or {@code R}), with an
 *               optional {@code " @ Nkg"} suffix
 */
public record ResultRequest(
        @NotBlank(message = "El resultado es obligatorio")
        @Size(max = 100, message = "El resultado no puede superar 100 caracteres")
        String result) {
}
