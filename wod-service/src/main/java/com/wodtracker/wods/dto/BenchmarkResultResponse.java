package com.wodtracker.wods.dto;

import com.wodtracker.wods.domain.BenchmarkType;
import java.time.LocalDateTime;

/**
 * @param score numeric value for charts: seconds for {@code FOR_TIME} (less is better), {@code R * 1000 + r} for
 *              {@code AMRAP} and rounds for {@code EMOM} (more is better)
 */
public record BenchmarkResultResponse(Long id, Long benchmarkId, String benchmarkName, BenchmarkType benchmarkType,
                                      String result, long score, LocalDateTime createdAt) {
}
