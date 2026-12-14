package com.wodtracker.wods.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.wodtracker.wods.domain.Benchmark;
import com.wodtracker.wods.domain.BenchmarkType;
import com.wodtracker.wods.dto.BenchmarkRequest;
import com.wodtracker.wods.dto.BenchmarkResponse;
import com.wodtracker.wods.exception.ConflictException;
import com.wodtracker.wods.exception.NotFoundException;
import com.wodtracker.wods.mapper.BenchmarkMapper;
import com.wodtracker.wods.repository.BenchmarkRepository;
import com.wodtracker.wods.repository.BenchmarkResultRepository;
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
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class BenchmarkServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-21T09:00:00Z"), ZoneId.of("Europe/Madrid"));
    private static final LocalDateTime DAY = LocalDateTime.of(2026, 3, 1, 19, 0);

    @Mock
    private BenchmarkRepository benchmarkRepository;
    @Mock
    private BenchmarkResultRepository resultRepository;

    private BenchmarkService service;
    private Benchmark fran;
    private Benchmark cindy;

    @BeforeEach
    void setUp() {
        service = new BenchmarkService(benchmarkRepository, resultRepository, new BenchmarkMapper(), CLOCK);
        fran = Fixtures.benchmark(1L, "Fran", BenchmarkType.FOR_TIME);
        cindy = Fixtures.benchmark(2L, "Cindy", BenchmarkType.AMRAP);
    }

    @Test
    void listShowsBestResultAccordingToEachType() {
        when(benchmarkRepository.findAll(Sort.by("name"))).thenReturn(List.of(cindy, fran,
                Fixtures.benchmark(3L, "Murph", BenchmarkType.FOR_TIME)));
        when(resultRepository.findByUserIdOrderByCreatedAtAscIdAsc(5L)).thenReturn(List.of(
                Fixtures.benchmarkResult(10L, 5L, fran, "05:30", DAY),
                Fixtures.benchmarkResult(11L, 5L, cindy, "15+8", DAY),
                Fixtures.benchmarkResult(12L, 5L, fran, "04:50 @ 43kg", DAY.plusDays(7)),
                Fixtures.benchmarkResult(13L, 5L, cindy, "14+20", DAY.plusDays(7)),
                Fixtures.benchmarkResult(14L, 5L, fran, "04:50", DAY.plusDays(14))));

        List<BenchmarkResponse> list = service.list(5L);

        assertThat(list).extracting(BenchmarkResponse::name).containsExactly("Cindy", "Fran", "Murph");
        assertThat(list.get(0).myBest().result()).isEqualTo("15+8");
        assertThat(list.get(0).myBest().score()).isEqualTo(15008);
        assertThat(list.get(1).myBest().resultId()).as("ties keep the earliest result").isEqualTo(12L);
        assertThat(list.get(1).myBest().score()).isEqualTo(290);
        assertThat(list.get(2).myBest()).isNull();
    }

    @Test
    void getIncludesBestOfThatBenchmark() {
        when(benchmarkRepository.findById(1L)).thenReturn(Optional.of(fran));
        when(resultRepository.findByUserIdAndBenchmarkIdOrderByCreatedAtAscIdAsc(5L, 1L))
                .thenReturn(List.of(Fixtures.benchmarkResult(10L, 5L, fran, "05:30", DAY)));

        assertThat(service.get(1L, 5L).myBest().result()).isEqualTo("05:30");
    }

    @Test
    void getMissingBenchmarkFails() {
        when(benchmarkRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(9L, 5L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void createRejectsDuplicatedNameIgnoringCase() {
        when(benchmarkRepository.existsByNameIgnoreCase("fran")).thenReturn(true);
        BenchmarkRequest request = new BenchmarkRequest(" fran ", "21-15-9", BenchmarkType.FOR_TIME);

        assertThatThrownBy(() -> service.create(request)).isInstanceOf(ConflictException.class);
        verify(benchmarkRepository, never()).save(any());
    }

    @Test
    void createStoresBenchmarkWithCreationDate() {
        when(benchmarkRepository.existsByNameIgnoreCase("Nancy")).thenReturn(false);
        when(benchmarkRepository.save(any(Benchmark.class))).thenAnswer(invocation -> {
            Benchmark saved = invocation.getArgument(0);
            saved.setId(20L);
            return saved;
        });

        BenchmarkResponse created = service.create(
                new BenchmarkRequest("Nancy", "5 rondas: 400 m carrera, 15 OHS", BenchmarkType.FOR_TIME));

        assertThat(created.id()).isEqualTo(20L);
        assertThat(created.createdAt()).isEqualTo(LocalDateTime.of(2026, 3, 21, 10, 0));
        assertThat(created.myBest()).isNull();
    }

    @Test
    void updateRejectsNameOfAnotherBenchmark() {
        when(benchmarkRepository.findById(1L)).thenReturn(Optional.of(fran));
        when(benchmarkRepository.existsByNameIgnoreCaseAndIdNot("Cindy", 1L)).thenReturn(true);
        BenchmarkRequest request = new BenchmarkRequest("Cindy", "21-15-9", BenchmarkType.FOR_TIME);

        assertThatThrownBy(() -> service.update(1L, request, 5L)).isInstanceOf(ConflictException.class);
    }

    @Test
    void updateCannotChangeTypeWithResults() {
        when(benchmarkRepository.findById(1L)).thenReturn(Optional.of(fran));
        when(resultRepository.existsByBenchmarkId(1L)).thenReturn(true);
        BenchmarkRequest request = new BenchmarkRequest("Fran", "21-15-9", BenchmarkType.AMRAP);

        assertThatThrownBy(() -> service.update(1L, request, 5L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("tipo");
    }

    @Test
    void updateChangesDescription() {
        when(benchmarkRepository.findById(1L)).thenReturn(Optional.of(fran));
        when(resultRepository.findByUserIdAndBenchmarkIdOrderByCreatedAtAscIdAsc(5L, 1L)).thenReturn(List.of());

        BenchmarkResponse updated = service.update(1L,
                new BenchmarkRequest("Fran", "21-15-9 Thrusters y Pull-ups", BenchmarkType.FOR_TIME), 5L);

        assertThat(updated.description()).isEqualTo("21-15-9 Thrusters y Pull-ups");
    }

    @Test
    void deleteRemovesBenchmark() {
        when(benchmarkRepository.findById(1L)).thenReturn(Optional.of(fran));

        service.delete(1L);

        verify(benchmarkRepository).delete(fran);
    }
}
