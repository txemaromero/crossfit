package com.wodtracker.wods.dto;

import com.wodtracker.wods.domain.BenchmarkType;
import java.time.LocalDateTime;

/**
 * @param myBest best result of the caller in this benchmark, or {@code null} if they have none
 */
public record BenchmarkResponse(Long id, String name, String description, BenchmarkType type,
                                LocalDateTime createdAt, BestResult myBest) {

    /**
     * @param score numeric value of the result (seconds, {@code R * 1000 + r} or rounds)
     */
    public record BestResult(Long resultId, String result, long score, LocalDateTime createdAt) {
    }
}
