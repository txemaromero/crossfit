package com.wodtracker.wods.support;

import com.wodtracker.wods.domain.Benchmark;
import com.wodtracker.wods.domain.BenchmarkResult;
import com.wodtracker.wods.domain.BenchmarkType;
import com.wodtracker.wods.domain.ExerciseType;
import com.wodtracker.wods.domain.PersonalRecord;
import com.wodtracker.wods.domain.ProposalStatus;
import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.domain.WodProposal;
import com.wodtracker.wods.domain.WodResult;
import com.wodtracker.wods.domain.WodType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class Fixtures {

    private Fixtures() {
    }

    public static Wod wod(Long id, WodType type, LocalDate date, boolean approved) {
        Wod wod = new Wod();
        wod.setId(id);
        wod.setName("WOD " + id);
        wod.setDescription("21-15-9\nThrusters\nPull-ups");
        wod.setType(type);
        wod.setDate(date);
        wod.setApproved(approved);
        return wod;
    }

    public static WodResult result(Long id, Long userId, Wod wod, String value) {
        WodResult result = new WodResult();
        result.setId(id);
        result.setUserId(userId);
        result.setWod(wod);
        result.setResult(value);
        result.setCreatedAt(LocalDateTime.of(2026, 3, 21, 10, 0));
        return result;
    }

    public static Benchmark benchmark(Long id, String name, BenchmarkType type) {
        Benchmark benchmark = new Benchmark();
        benchmark.setId(id);
        benchmark.setName(name);
        benchmark.setDescription("Descripción de " + name);
        benchmark.setType(type);
        benchmark.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        return benchmark;
    }

    public static BenchmarkResult benchmarkResult(Long id, Long userId, Benchmark benchmark, String value,
                                                  LocalDateTime createdAt) {
        BenchmarkResult result = new BenchmarkResult();
        result.setId(id);
        result.setUserId(userId);
        result.setBenchmark(benchmark);
        result.setResult(value);
        result.setCreatedAt(createdAt);
        return result;
    }

    public static PersonalRecord record(Long id, Long userId, ExerciseType exercise, String weight,
                                        LocalDateTime createdAt) {
        PersonalRecord record = new PersonalRecord();
        record.setId(id);
        record.setUserId(userId);
        record.setExercise(exercise);
        record.setWeight(new BigDecimal(weight));
        record.setCreatedAt(createdAt);
        return record;
    }

    public static WodProposal proposal(Long id, Long userId, ProposalStatus status) {
        WodProposal proposal = new WodProposal();
        proposal.setId(id);
        proposal.setUserId(userId);
        proposal.setName("Propuesta " + id);
        proposal.setDescription("10 rondas de 10 burpees");
        proposal.setType(WodType.FOR_TIME);
        proposal.setStatus(status);
        proposal.setCreatedAt(LocalDateTime.of(2026, 3, 20, 12, 0));
        return proposal;
    }
}
