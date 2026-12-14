package com.wodtracker.wods.dto;

import com.wodtracker.wods.domain.ExerciseType;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A logged lift; {@code weight} in kg. */
public record PersonalRecordResponse(Long id, ExerciseType exercise, BigDecimal weight, LocalDateTime createdAt) {
}
