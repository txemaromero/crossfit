package com.wodtracker.wods.dto;

import com.wodtracker.wods.domain.BenchmarkType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Benchmark creation or edition by an administrator. */
public record BenchmarkRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
        String name,

        @NotBlank(message = "La descripción es obligatoria")
        @Size(max = 5000, message = "La descripción no puede superar 5000 caracteres")
        String description,

        @NotNull(message = "El tipo es obligatorio")
        BenchmarkType type) {
}
