package com.wodtracker.wods.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.wodtracker.wods.domain.Benchmark;
import com.wodtracker.wods.domain.BenchmarkResult;
import com.wodtracker.wods.domain.BenchmarkType;
import com.wodtracker.wods.dto.BenchmarkResultResponse;
import com.wodtracker.wods.dto.ResultRequest;
import com.wodtracker.wods.exception.BadRequestException;
import com.wodtracker.wods.exception.ForbiddenException;
import com.wodtracker.wods.exception.NotFoundException;
import com.wodtracker.wods.mapper.BenchmarkMapper;
import com.wodtracker.wods.repository.BenchmarkResultRepository;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.support.Fixtures;
import java.time.Clock;
import java.time.Instant;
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
class BenchmarkResultServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-21T09:00:00Z"), ZoneId.of("Europe/Madrid"));

    @Mock
    private BenchmarkResultRepository resultRepository;
    @Mock
    private BenchmarkService benchmarkService;

    private BenchmarkResultService service;
    private Benchmark cindy;

    @BeforeEach
    void setUp() {
        service = new BenchmarkResultService(resultRepository, benchmarkService, new BenchmarkMapper(), CLOCK);
        cindy = Fixtures.benchmark(2L, "Cindy", BenchmarkType.AMRAP);
    }

    @Test
    void registerNormalizesAndScoresResult() {
        when(benchmarkService.findBenchmark(2L)).thenReturn(cindy);
        when(resultRepository.save(any(BenchmarkResult.class))).thenAnswer(invocation -> {
            BenchmarkResult saved = invocation.getArgument(0);
            saved.setId(30L);
            return saved;
        });

        BenchmarkResultResponse response = service.register(2L, new ResultRequest(" 18 + 7 "), 5L);

        assertThat(response.result()).isEqualTo("18+7");
        assertThat(response.score()).isEqualTo(18007);
        assertThat(response.benchmarkName()).isEqualTo("Cindy");
        assertThat(response.createdAt()).isEqualTo(LocalDateTime.of(2026, 3, 21, 10, 0));
    }

    @Test
    void registerRejectsWrongFormat() {
        when(benchmarkService.findBenchmark(2L)).thenReturn(cindy);
        ResultRequest request = new ResultRequest("05:30");

        assertThatThrownBy(() -> service.register(2L, request, 5L))
                .isInstanceOfSatisfying(BadRequestException.class,
                        ex -> assertThat(ex.getErrors()).containsKey("result"));
        verify(resultRepository, never()).save(any());
    }

    @Test
    void historyIsChronologicalWithScores() {
        when(benchmarkService.findBenchmark(2L)).thenReturn(cindy);
        when(resultRepository.findByUserIdAndBenchmarkIdOrderByCreatedAtAscIdAsc(5L, 2L)).thenReturn(List.of(
                Fixtures.benchmarkResult(1L, 5L, cindy, "15+8", LocalDateTime.of(2026, 3, 1, 19, 0)),
                Fixtures.benchmarkResult(2L, 5L, cindy, "17+2", LocalDateTime.of(2026, 3, 15, 19, 0))));

        assertThat(service.history(2L, 5L)).extracting(BenchmarkResultResponse::score)
                .containsExactly(15008L, 17002L);
    }

    @Test
    void historyOfMissingBenchmarkFails() {
        when(benchmarkService.findBenchmark(9L)).thenThrow(NotFoundException.benchmark(9L));

        assertThatThrownBy(() -> service.history(9L, 5L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void onlyTheOwnerDeletesAResult() {
        BenchmarkResult result = Fixtures.benchmarkResult(1L, 5L, cindy, "15+8", LocalDateTime.of(2026, 3, 1, 19, 0));
        when(resultRepository.findWithBenchmarkById(1L)).thenReturn(Optional.of(result));
        AuthenticatedUser otherAdmin = new AuthenticatedUser(6L, true);

        assertThatThrownBy(() -> service.delete(1L, otherAdmin)).isInstanceOf(ForbiddenException.class);
        service.delete(1L, new AuthenticatedUser(5L, false));

        verify(resultRepository).delete(result);
    }

    @Test
    void deletingMissingResultFails() {
        when(resultRepository.findWithBenchmarkById(9L)).thenReturn(Optional.empty());
        AuthenticatedUser user = new AuthenticatedUser(5L, false);

        assertThatThrownBy(() -> service.delete(9L, user)).isInstanceOf(NotFoundException.class);
    }
}
