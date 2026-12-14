package com.wodtracker.wods.dto;

import com.wodtracker.wods.domain.WodType;
import java.time.LocalDate;

/**
 * @param myResult result of the caller in this WOD, or {@code null} if they have not registered one yet
 */
public record WodResponse(Long id, String name, String description, WodType type, LocalDate date, boolean approved,
                          ResultSummary myResult) {
}
