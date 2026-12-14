package com.wodtracker.wods.dto;

import com.wodtracker.wods.domain.WodType;
import java.time.LocalDate;

/** Optional filters of the WOD catalogue (inclusive date range and type). */
public record WodFilter(LocalDate from, LocalDate to, WodType type) {
}
