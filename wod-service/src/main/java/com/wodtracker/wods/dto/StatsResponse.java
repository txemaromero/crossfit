package com.wodtracker.wods.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Personal statistics of the caller.
 *
 * @param totals         all-time counters
 * @param weeklyActivity activity of the last 30 days grouped by week (Monday first), oldest week first
 * @param lastResult     most recent WOD or benchmark result, or {@code null}
 */
public record StatsResponse(Totals totals, List<WeekActivity> weeklyActivity, LastResult lastResult) {

    /**
     * @param wodsCompleted    WOD results registered
     * @param benchmarkResults benchmark results registered
     * @param personalRecords  lifts logged
     */
    public record Totals(long wodsCompleted, long benchmarkResults, long personalRecords) {
    }

    /**
     * @param weekStart Monday of the week (the first week may start before the 30-day window)
     */
    public record WeekActivity(LocalDate weekStart, long wods, long benchmarks, long personalRecords) {
    }

    /**
     * @param kind        {@code WOD} or {@code BENCHMARK}
     * @param referenceId id of the WOD or benchmark
     * @param type        {@code FOR_TIME}, {@code AMRAP} or {@code EMOM}
     */
    public record LastResult(String kind, Long referenceId, String name, String type, String result,
                             LocalDateTime createdAt) {
    }
}
