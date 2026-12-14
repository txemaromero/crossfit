package com.wodtracker.wods.mapper;

import com.wodtracker.wods.domain.Benchmark;
import com.wodtracker.wods.domain.BenchmarkResult;
import com.wodtracker.wods.domain.ResultFormat;
import com.wodtracker.wods.dto.BenchmarkRequest;
import com.wodtracker.wods.dto.BenchmarkResponse;
import com.wodtracker.wods.dto.BenchmarkResponse.BestResult;
import com.wodtracker.wods.dto.BenchmarkResultResponse;
import org.springframework.stereotype.Component;

@Component
public class BenchmarkMapper {

    public BenchmarkResponse toResponse(Benchmark benchmark, BestResult myBest) {
        return new BenchmarkResponse(benchmark.getId(), benchmark.getName(), benchmark.getDescription(),
                benchmark.getType(), benchmark.getCreatedAt(), myBest);
    }

    public void apply(BenchmarkRequest request, Benchmark benchmark) {
        benchmark.setName(request.name().trim());
        benchmark.setDescription(request.description().strip());
        benchmark.setType(request.type());
    }

    public BenchmarkResultResponse toResultResponse(BenchmarkResult result) {
        Benchmark benchmark = result.getBenchmark();
        return new BenchmarkResultResponse(result.getId(), benchmark.getId(), benchmark.getName(),
                benchmark.getType(), result.getResult(), score(result), result.getCreatedAt());
    }

    public BestResult toBest(BenchmarkResult result) {
        return new BestResult(result.getId(), result.getResult(), score(result), result.getCreatedAt());
    }

    /** Numeric value of a stored (always canonical) result, according to the benchmark type. */
    public long score(BenchmarkResult result) {
        return ResultFormat.parse(result.getBenchmark().getType().scoreKind(), result.getResult()).score();
    }
}
