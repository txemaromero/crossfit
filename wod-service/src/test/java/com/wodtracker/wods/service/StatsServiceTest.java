package com.wodtracker.wods.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.wodtracker.wods.domain.BenchmarkType;
import com.wodtracker.wods.domain.WodType;
import com.wodtracker.wods.dto.StatsResponse;
import com.wodtracker.wods.dto.StatsResponse.WeekActivity;
import com.wodtracker.wods.repository.BenchmarkResultRepository;
import com.wodtracker.wods.repository.PersonalRecordRepository;
import com.wodtracker.wods.repository.WodResultRepository;
import com.wodtracker.wods.support.Fixtures;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StatsServiceTest {

    /** Saturday 21 March 2026: the 30-day window starts on Friday 20 February. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-21T09:00:00Z"), ZoneId.of("Europe/Madrid"));
    private static final LocalDateTime SINCE = LocalDateTime.of(2026, 2, 20, 0, 0);

    @Mock
    private WodResultRepository wodResultRepository;
    @Mock
    private BenchmarkResultRepository benchmarkResultRepository;
    @Mock
    private PersonalRecordRepository personalRecordRepository;

    private StatsService service;

    @BeforeEach
    void setUp() {
        service = new StatsService(wodResultRepository, benchmarkResultRepository, personalRecordRepository, CLOCK);
        when(wodResultRepository.countByUserId(5L)).thenReturn(12L);
        when(benchmarkResultRepository.countByUserId(5L)).thenReturn(4L);
        when(personalRecordRepository.countByUserId(5L)).thenReturn(7L);
    }

    @Test
    void groupsTheLast30DaysByWeekStartingOnMonday() {
        when(wodResultRepository.findCreatedAtSince(5L, SINCE)).thenReturn(List.of(
                LocalDateTime.of(2026, 2, 20, 19, 0),
                LocalDateTime.of(2026, 3, 16, 7, 0),
                LocalDateTime.of(2026, 3, 21, 8, 0)));
        when(benchmarkResultRepository.findCreatedAtSince(5L, SINCE))
                .thenReturn(List.of(LocalDateTime.of(2026, 3, 2, 19, 0)));
        when(personalRecordRepository.findCreatedAtSince(5L, SINCE))
                .thenReturn(List.of(LocalDateTime.of(2026, 3, 8, 19, 0), LocalDateTime.of(2026, 3, 9, 19, 0)));

        StatsResponse stats = service.forUser(5L);

        assertThat(stats.totals()).isEqualTo(new StatsResponse.Totals(12, 4, 7));
        assertThat(stats.weeklyActivity()).containsExactly(
                new WeekActivity(LocalDate.of(2026, 2, 16), 1, 0, 0),
                new WeekActivity(LocalDate.of(2026, 2, 23), 0, 0, 0),
                new WeekActivity(LocalDate.of(2026, 3, 2), 0, 1, 1),
                new WeekActivity(LocalDate.of(2026, 3, 9), 0, 0, 1),
                new WeekActivity(LocalDate.of(2026, 3, 16), 2, 0, 0));
    }

    @Test
    void lastResultIsTheMostRecentOfWodsAndBenchmarks() {
        stubEmptyActivity();
        when(wodResultRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(5L)).thenReturn(Optional.of(
                Fixtures.result(1L, 5L, Fixtures.wod(3L, WodType.AMRAP, LocalDate.of(2026, 3, 20), true), "12+5")));
        when(benchmarkResultRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(5L)).thenReturn(Optional.of(
                Fixtures.benchmarkResult(2L, 5L, Fixtures.benchmark(1L, "Fran", BenchmarkType.FOR_TIME), "04:30",
                        LocalDateTime.of(2026, 3, 21, 11, 0))));

        StatsResponse.LastResult last = service.forUser(5L).lastResult();

        assertThat(last.kind()).isEqualTo("BENCHMARK");
        assertThat(last.name()).isEqualTo("Fran");
        assertThat(last.type()).isEqualTo("FOR_TIME");
        assertThat(last.referenceId()).isEqualTo(1L);
    }

    @Test
    void lastResultFallsBackToTheOnlyKindAvailable() {
        stubEmptyActivity();
        when(wodResultRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(5L)).thenReturn(Optional.of(
                Fixtures.result(1L, 5L, Fixtures.wod(3L, WodType.EMOM, LocalDate.of(2026, 3, 20), true), "10")));
        when(benchmarkResultRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(5L)).thenReturn(Optional.empty());

        assertThat(service.forUser(5L).lastResult().kind()).isEqualTo("WOD");
    }

    @Test
    void newAthleteHasNoLastResult() {
        stubEmptyActivity();
        when(wodResultRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(5L)).thenReturn(Optional.empty());
        when(benchmarkResultRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(5L)).thenReturn(Optional.empty());

        StatsResponse stats = service.forUser(5L);

        assertThat(stats.lastResult()).isNull();
        assertThat(stats.weeklyActivity()).hasSize(5).allMatch(week -> week.wods() == 0);
    }

    private void stubEmptyActivity() {
        when(wodResultRepository.findCreatedAtSince(5L, SINCE)).thenReturn(List.of());
        when(benchmarkResultRepository.findCreatedAtSince(5L, SINCE)).thenReturn(List.of());
        when(personalRecordRepository.findCreatedAtSince(5L, SINCE)).thenReturn(List.of());
    }
}
