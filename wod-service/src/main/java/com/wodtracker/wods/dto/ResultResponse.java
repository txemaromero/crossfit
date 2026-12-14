package com.wodtracker.wods.dto;

import com.wodtracker.wods.domain.WodType;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** A result with the data of its WOD, as listed in the history. */
public record ResultResponse(Long id, Long wodId, String wodName, WodType wodType, LocalDate wodDate, String result,
                             LocalDateTime createdAt) {
}
