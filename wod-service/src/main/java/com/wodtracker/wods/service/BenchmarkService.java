package com.wodtracker.wods.service;

import com.wodtracker.wods.domain.Benchmark;
import com.wodtracker.wods.domain.BenchmarkResult;
import com.wodtracker.wods.dto.BenchmarkRequest;
import com.wodtracker.wods.dto.BenchmarkResponse;
import com.wodtracker.wods.dto.BenchmarkResponse.BestResult;
import com.wodtracker.wods.exception.ConflictException;
import com.wodtracker.wods.exception.NotFoundException;
import com.wodtracker.wods.mapper.BenchmarkMapper;
import com.wodtracker.wods.repository.BenchmarkRepository;
import com.wodtracker.wods.repository.BenchmarkResultRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Benchmark catalogue with the caller's best marks (RF-06, HU-04) and its management (RF-13, HU-12). */
@Slf4j
@Service
@RequiredArgsConstructor
public class BenchmarkService {

    private final BenchmarkRepository benchmarkRepository;
    private final BenchmarkResultRepository resultRepository;
    private final BenchmarkMapper benchmarkMapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<BenchmarkResponse> list(Long userId) {
        Map<Long, BestResult> best = bestResults(resultRepository.findByUserIdOrderByCreatedAtAscIdAsc(userId));
        return benchmarkRepository.findAll(Sort.by("name")).stream()
                .map(benchmark -> benchmarkMapper.toResponse(benchmark, best.get(benchmark.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public BenchmarkResponse get(Long id, Long userId) {
        Benchmark benchmark = findBenchmark(id);
        Map<Long, BestResult> best =
                bestResults(resultRepository.findByUserIdAndBenchmarkIdOrderByCreatedAtAscIdAsc(userId, id));
        return benchmarkMapper.toResponse(benchmark, best.get(id));
    }

    @Transactional
    public BenchmarkResponse create(BenchmarkRequest request) {
        if (benchmarkRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw duplicatedName(request);
        }
        Benchmark benchmark = new Benchmark();
        benchmarkMapper.apply(request, benchmark);
        benchmark.setCreatedAt(LocalDateTime.now(clock));
        Benchmark saved = benchmarkRepository.save(benchmark);
        log.info("Benchmark {} created", saved.getId());
        return benchmarkMapper.toResponse(saved, null);
    }

    @Transactional
    public BenchmarkResponse update(Long id, BenchmarkRequest request, Long userId) {
        Benchmark benchmark = findBenchmark(id);
        if (benchmarkRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw duplicatedName(request);
        }
        if (benchmark.getType() != request.type() && resultRepository.existsByBenchmarkId(id)) {
            throw new ConflictException(
                    "No se puede cambiar el tipo de un benchmark que ya tiene resultados registrados");
        }
        benchmarkMapper.apply(request, benchmark);
        return get(id, userId);
    }

    /** Deletes the benchmark; the database removes its results ({@code ON DELETE CASCADE}). */
    @Transactional
    public void delete(Long id) {
        benchmarkRepository.delete(findBenchmark(id));
        log.info("Benchmark {} deleted with its results", id);
    }

    @Transactional(readOnly = true)
    public Benchmark findBenchmark(Long id) {
        return benchmarkRepository.findById(id).orElseThrow(() -> NotFoundException.benchmark(id));
    }

    /** Best result per benchmark; on a tie the earliest one is kept (results come in chronological order). */
    private Map<Long, BestResult> bestResults(List<BenchmarkResult> chronologicalResults) {
        Map<Long, BestResult> best = new HashMap<>();
        for (BenchmarkResult result : chronologicalResults) {
            BestResult candidate = benchmarkMapper.toBest(result);
            best.merge(result.getBenchmark().getId(), candidate, (current, challenger) ->
                    result.getBenchmark().getType().scoreKind().isBetter(challenger.score(), current.score())
                            ? challenger : current);
        }
        return best;
    }

    private static ConflictException duplicatedName(BenchmarkRequest request) {
        return new ConflictException("Ya existe un benchmark llamado " + request.name().trim());
    }
}
