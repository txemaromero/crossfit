package com.wodtracker.wods.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.wodtracker.wods.domain.Benchmark;
import com.wodtracker.wods.domain.BenchmarkResult;
import com.wodtracker.wods.domain.BenchmarkType;
import com.wodtracker.wods.domain.ExerciseType;
import com.wodtracker.wods.domain.PersonalRecord;
import com.wodtracker.wods.domain.ProposalStatus;
import com.wodtracker.wods.domain.WodProposal;
import com.wodtracker.wods.domain.WodType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Benchmarks seed, benchmark results, personal records and proposals on the Flyway schema (H2, PostgreSQL mode). */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TrainingDataRepositoryTest {

    private static final LocalDateTime DAY = LocalDateTime.of(2026, 3, 1, 19, 0);

    @Autowired
    private BenchmarkRepository benchmarkRepository;
    @Autowired
    private BenchmarkResultRepository benchmarkResultRepository;
    @Autowired
    private PersonalRecordRepository recordRepository;
    @Autowired
    private WodProposalRepository proposalRepository;
    @Autowired
    private TestEntityManager entityManager;

    private Benchmark fran;
    private Benchmark cindy;

    @BeforeEach
    void setUp() {
        benchmarkResultRepository.deleteAll();
        recordRepository.deleteAll();
        proposalRepository.deleteAll();
        fran = benchmarkRepository.findByName("Fran").orElseThrow();
        cindy = benchmarkRepository.findByName("Cindy").orElseThrow();
    }

    @Test
    void classicBenchmarksAreSeededWithTheirType() {
        assertThat(benchmarkRepository.findAll(Sort.by("name"))).extracting(Benchmark::getName).containsExactly(
                "Annie", "Cindy", "Diane", "Elizabeth", "Fran", "Grace", "Helen", "Isabel", "Karen", "Murph");
        assertThat(cindy.getType()).isEqualTo(BenchmarkType.AMRAP);
        assertThat(fran.getType()).isEqualTo(BenchmarkType.FOR_TIME);
        assertThat(fran.getDescription()).contains("Thrusters (43/29 kg)\n- Pull-ups");
        assertThat(fran.getCreatedAt()).isNotNull();
        assertThat(benchmarkRepository.existsByNameIgnoreCase("murph")).isTrue();
        assertThat(benchmarkRepository.existsByNameIgnoreCaseAndIdNot("fran", fran.getId())).isFalse();
    }

    @Test
    void benchmarkResultQueries() {
        benchmarkResultRepository.save(benchmarkResult(5L, fran, "05:30", DAY));
        benchmarkResultRepository.save(benchmarkResult(5L, cindy, "15+8", DAY.plusDays(2)));
        benchmarkResultRepository.save(benchmarkResult(5L, fran, "04:50", DAY.plusDays(10)));
        benchmarkResultRepository.save(benchmarkResult(6L, fran, "03:10", DAY.plusDays(11)));

        assertThat(benchmarkResultRepository.findByUserIdAndBenchmarkIdOrderByCreatedAtAscIdAsc(5L, fran.getId()))
                .extracting(BenchmarkResult::getResult).containsExactly("05:30", "04:50");
        assertThat(benchmarkResultRepository.findByUserIdOrderByCreatedAtAscIdAsc(5L)).hasSize(3);
        assertThat(benchmarkResultRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(5L))
                .get().extracting(BenchmarkResult::getResult).isEqualTo("04:50");
        assertThat(benchmarkResultRepository.findCreatedAtSince(5L, DAY.plusDays(1))).hasSize(2);
        assertThat(benchmarkResultRepository.countByUserId(5L)).isEqualTo(3);
        assertThat(benchmarkResultRepository.existsByBenchmarkId(cindy.getId())).isTrue();

        assertThat(benchmarkResultRepository.deleteByUserId(5L)).isEqualTo(3);
        assertThat(benchmarkResultRepository.findAll()).extracting(BenchmarkResult::getUserId).containsExactly(6L);
    }

    @Test
    void deletingABenchmarkCascadesToItsResults() {
        benchmarkResultRepository.save(benchmarkResult(5L, fran, "05:30", DAY));
        benchmarkResultRepository.save(benchmarkResult(5L, cindy, "15+8", DAY));
        entityManager.flush();
        entityManager.clear();

        benchmarkRepository.deleteById(fran.getId());
        entityManager.flush();
        entityManager.clear();

        assertThat(benchmarkResultRepository.findAll()).extracting(BenchmarkResult::getResult).containsExactly("15+8");
    }

    @Test
    void personalRecordQueries() {
        recordRepository.save(record(5L, ExerciseType.BACK_SQUAT, "110.00", DAY));
        recordRepository.save(record(5L, ExerciseType.DEADLIFT, "150.50", DAY.plusDays(1)));
        recordRepository.save(record(5L, ExerciseType.BACK_SQUAT, "115.00", DAY.plusDays(5)));
        recordRepository.save(record(6L, ExerciseType.BACK_SQUAT, "90.00", DAY));
        entityManager.flush();
        entityManager.clear();

        assertThat(recordRepository.findByUserIdAndExerciseOrderByCreatedAtAscIdAsc(5L, ExerciseType.BACK_SQUAT))
                .extracting(PersonalRecord::getWeight)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("110"), new BigDecimal("115"));
        assertThat(recordRepository.findByUserIdOrderByCreatedAtAscIdAsc(5L)).hasSize(3);
        assertThat(recordRepository.findCreatedAtSince(5L, DAY.plusDays(1))).hasSize(2);
        assertThat(recordRepository.countByUserId(5L)).isEqualTo(3);
        assertThat(recordRepository.deleteByUserId(5L)).isEqualTo(3);
        assertThat(recordRepository.count()).isEqualTo(1);
    }

    @Test
    void proposalQueries() {
        WodProposal pending = proposalRepository.save(proposal(5L, "Tabata", ProposalStatus.PENDING, DAY));
        proposalRepository.save(proposal(5L, "Burpees", ProposalStatus.REJECTED, DAY.plusDays(1)));
        proposalRepository.save(proposal(6L, "Remo", ProposalStatus.PENDING, DAY.plusDays(2)));

        assertThat(proposalRepository.findByUserIdOrderByCreatedAtDescIdDesc(5L)).extracting(WodProposal::getName)
                .containsExactly("Burpees", "Tabata");
        assertThat(proposalRepository.findByStatus(ProposalStatus.PENDING, PageRequest.of(0, 10, Sort.by("name")))
                .map(WodProposal::getName).getContent()).containsExactly("Remo", "Tabata");
        assertThat(proposalRepository.findForUpdate(pending.getId())).contains(pending);

        assertThat(proposalRepository.deleteByUserId(5L)).isEqualTo(2);
        assertThat(proposalRepository.findAll()).extracting(WodProposal::getUserId).containsExactly(6L);
    }

    private static BenchmarkResult benchmarkResult(Long userId, Benchmark benchmark, String value,
                                                   LocalDateTime createdAt) {
        BenchmarkResult result = new BenchmarkResult();
        result.setUserId(userId);
        result.setBenchmark(benchmark);
        result.setResult(value);
        result.setCreatedAt(createdAt);
        return result;
    }

    private static PersonalRecord record(Long userId, ExerciseType exercise, String weight, LocalDateTime createdAt) {
        PersonalRecord record = new PersonalRecord();
        record.setUserId(userId);
        record.setExercise(exercise);
        record.setWeight(new BigDecimal(weight));
        record.setCreatedAt(createdAt);
        return record;
    }

    private static WodProposal proposal(Long userId, String name, ProposalStatus status, LocalDateTime createdAt) {
        WodProposal proposal = new WodProposal();
        proposal.setUserId(userId);
        proposal.setName(name);
        proposal.setDescription("Descripción de " + name);
        proposal.setType(WodType.AMRAP);
        proposal.setStatus(status);
        proposal.setCreatedAt(createdAt);
        return proposal;
    }
}
