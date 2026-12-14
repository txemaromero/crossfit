package com.wodtracker.wods.service;

import com.wodtracker.wods.domain.Benchmark;
import com.wodtracker.wods.domain.BenchmarkResult;
import com.wodtracker.wods.domain.InvalidResultException;
import com.wodtracker.wods.domain.ResultFormat;
import com.wodtracker.wods.dto.BenchmarkResultResponse;
import com.wodtracker.wods.dto.ResultRequest;
import com.wodtracker.wods.exception.BadRequestException;
import com.wodtracker.wods.exception.ForbiddenException;
import com.wodtracker.wods.exception.NotFoundException;
import com.wodtracker.wods.mapper.BenchmarkMapper;
import com.wodtracker.wods.repository.BenchmarkResultRepository;
import com.wodtracker.wods.security.AuthenticatedUser;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Athletes' benchmark results (RF-07, HU-05) and their evolution (RF-09). Only the owner can delete one. */
@Slf4j
@Service
@RequiredArgsConstructor
public class BenchmarkResultService {

    private final BenchmarkResultRepository resultRepository;
    private final BenchmarkService benchmarkService;
    private final BenchmarkMapper benchmarkMapper;
    private final Clock clock;

    @Transactional
    public BenchmarkResultResponse register(Long benchmarkId, ResultRequest request, Long userId) {
        Benchmark benchmark = benchmarkService.findBenchmark(benchmarkId);
        String canonical;
        try {
            canonical = ResultFormat.parse(benchmark.getType().scoreKind(), request.result()).text();
        } catch (InvalidResultException ex) {
            throw BadRequestException.forField(ResultService.RESULT_FIELD, ex.getMessage());
        }
        BenchmarkResult result = new BenchmarkResult();
        result.setBenchmark(benchmark);
        result.setUserId(userId);
        result.setResult(canonical);
        result.setCreatedAt(LocalDateTime.now(clock));
        BenchmarkResult saved = resultRepository.save(result);
        log.info("User {} registered result {} for benchmark {}", userId, saved.getId(), benchmarkId);
        return benchmarkMapper.toResultResponse(saved);
    }

    /** The caller's results in a benchmark, oldest first, with the numeric score for the evolution chart. */
    @Transactional(readOnly = true)
    public List<BenchmarkResultResponse> history(Long benchmarkId, Long userId) {
        benchmarkService.findBenchmark(benchmarkId);
        return resultRepository.findByUserIdAndBenchmarkIdOrderByCreatedAtAscIdAsc(userId, benchmarkId).stream()
                .map(benchmarkMapper::toResultResponse)
                .toList();
    }

    @Transactional
    public void delete(Long id, AuthenticatedUser user) {
        BenchmarkResult result = resultRepository.findWithBenchmarkById(id)
                .orElseThrow(() -> NotFoundException.benchmarkResult(id));
        if (!result.getUserId().equals(user.id())) {
            throw new ForbiddenException("No puedes eliminar resultados de otros usuarios");
        }
        resultRepository.delete(result);
        log.info("User {} deleted benchmark result {}", user.id(), id);
    }
}
