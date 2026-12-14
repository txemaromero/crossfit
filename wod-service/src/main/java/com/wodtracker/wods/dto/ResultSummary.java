package com.wodtracker.wods.dto;

import java.time.LocalDateTime;

/** Short view of the caller's own result, embedded in {@link WodResponse}. */
public record ResultSummary(Long id, String result, LocalDateTime createdAt) {
}
