package com.wodtracker.wods.dto;

import com.wodtracker.wods.domain.ExerciseType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record PersonalRecordRequest(
        @NotNull(message = "El ejercicio es obligatorio")
        ExerciseType exercise,

        @NotNull(message = "El peso es obligatorio")
        @Positive(message = "El peso debe ser mayor que 0")
        @DecimalMax(value = "999.99", message = "El peso no puede superar 999,99 kg")
        @Digits(integer = 3, fraction = 2, message = "El peso admite como máximo 2 decimales")
        BigDecimal weight) {
}
