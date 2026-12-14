package com.wodtracker.wods.service;

import com.wodtracker.wods.domain.BenchmarkResult;
import com.wodtracker.wods.domain.WodResult;
import com.wodtracker.wods.dto.StatsResponse;
import com.wodtracker.wods.dto.StatsResponse.LastResult;
import com.wodtracker.wods.dto.StatsResponse.Totals;
import com.wodtracker.wods.dto.StatsResponse.WeekActivity;
import com.wodtracker.wods.repository.BenchmarkResultRepository;
import com.wodtracker.wods.repository.PersonalRecordRepository;
import com.wodtracker.wods.repository.WodResultRepository;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Personal statistics: totals, weekly activity of the last 30 days and last result. */
@Service
@RequiredArgsConstructor
public class StatsService {

    static final int WINDOW_DAYS = 30;

    private final WodResultRepository wodResultRepository;
    private final BenchmarkResultRepository benchmarkResultRepository;
    private final PersonalRecordRepository personalRecordRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public StatsResponse forUser(Long userId) {
        Totals totals = new Totals(wodResultRepository.countByUserId(userId),
                benchmarkResultRepository.countByUserId(userId), personalRecordRepository.countByUserId(userId));
        return new StatsResponse(totals, weeklyActivity(userId), lastResult(userId));
    }

    private List<WeekActivity> weeklyActivity(Long userId) {
        LocalDate today = LocalDate.now(clock);
        LocalDateTime since = today.minusDays(WINDOW_DAYS - 1L).atStartOfDay();
        Map<LocalDate, Long> wods = countByWeek(wodResultRepository.findCreatedAtSince(userId, since));
        Map<LocalDate, Long> benchmarks = countByWeek(benchmarkResultRepository.findCreatedAtSince(userId, since));
        Map<LocalDate, Long> records = countByWeek(personalRecordRepository.findCreatedAtSince(userId, since));
        List<WeekActivity> weeks = new ArrayList<>();
        for (LocalDate week = weekOf(since.toLocalDate()); !week.isAfter(weekOf(today)); week = week.plusWeeks(1)) {
            weeks.add(new WeekActivity(week, wods.getOrDefault(week, 0L), benchmarks.getOrDefault(week, 0L),
                    records.getOrDefault(week, 0L)));
        }
        return weeks;
    }

    private LastResult lastResult(Long userId) {
        Optional<LastResult> wod = wodResultRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(userId)
                .map(StatsService::fromWod);
        Optional<LastResult> benchmark = benchmarkResultRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(userId)
                .map(StatsService::fromBenchmark);
        if (wod.isEmpty()) {
            return benchmark.orElse(null);
        }
        if (benchmark.isEmpty()) {
            return wod.get();
        }
        return benchmark.get().createdAt().isAfter(wod.get().createdAt()) ? benchmark.get() : wod.get();
    }

    private static LastResult fromWod(WodResult result) {
        return new LastResult("WOD", result.getWod().getId(), result.getWod().getName(),
                result.getWod().getType().name(), result.getResult(), result.getCreatedAt());
    }

    private static LastResult fromBenchmark(BenchmarkResult result) {
        return new LastResult("BENCHMARK", result.getBenchmark().getId(), result.getBenchmark().getName(),
                result.getBenchmark().getType().name(), result.getResult(), result.getCreatedAt());
    }

    private static Map<LocalDate, Long> countByWeek(List<LocalDateTime> timestamps) {
        return timestamps.stream().map(LocalDateTime::toLocalDate).map(StatsService::weekOf)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    }

    private static LocalDate weekOf(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
