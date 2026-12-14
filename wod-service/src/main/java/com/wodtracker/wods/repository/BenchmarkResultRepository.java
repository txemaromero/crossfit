package com.wodtracker.wods.repository;

import com.wodtracker.wods.domain.BenchmarkResult;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BenchmarkResultRepository extends JpaRepository<BenchmarkResult, Long> {

    @EntityGraph(attributePaths = "benchmark")
    Optional<BenchmarkResult> findWithBenchmarkById(Long id);

    /** Chronological results of a user in every benchmark. */
    @EntityGraph(attributePaths = "benchmark")
    List<BenchmarkResult> findByUserIdOrderByCreatedAtAscIdAsc(Long userId);

    /** Chronological results of a user in one benchmark (evolution chart). */
    @EntityGraph(attributePaths = "benchmark")
    List<BenchmarkResult> findByUserIdAndBenchmarkIdOrderByCreatedAtAscIdAsc(Long userId, Long benchmarkId);

    @EntityGraph(attributePaths = "benchmark")
    Optional<BenchmarkResult> findFirstByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    boolean existsByBenchmarkId(Long benchmarkId);

    long countByUserId(Long userId);

    @Query("select r.createdAt from BenchmarkResult r where r.userId = :userId and r.createdAt >= :since")
    List<LocalDateTime> findCreatedAtSince(@Param("userId") Long userId, @Param("since") LocalDateTime since);

    @Modifying
    @Query("delete from BenchmarkResult r where r.userId = :userId")
    int deleteByUserId(@Param("userId") Long userId);
}
