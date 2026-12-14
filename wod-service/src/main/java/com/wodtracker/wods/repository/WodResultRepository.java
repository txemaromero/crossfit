package com.wodtracker.wods.repository;

import com.wodtracker.wods.domain.WodResult;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WodResultRepository extends JpaRepository<WodResult, Long> {

    @EntityGraph(attributePaths = "wod")
    Optional<WodResult> findWithWodById(Long id);

    @EntityGraph(attributePaths = "wod")
    Page<WodResult> findByUserId(Long userId, Pageable pageable);

    List<WodResult> findByUserIdAndWodIdIn(Long userId, Collection<Long> wodIds);

    boolean existsByUserIdAndWodId(Long userId, Long wodId);

    boolean existsByWodId(Long wodId);

    long countByUserId(Long userId);

    @EntityGraph(attributePaths = "wod")
    Optional<WodResult> findFirstByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    @Query("select r.createdAt from WodResult r where r.userId = :userId and r.createdAt >= :since")
    List<LocalDateTime> findCreatedAtSince(@Param("userId") Long userId, @Param("since") LocalDateTime since);

    @Modifying
    @Query("delete from WodResult r where r.userId = :userId")
    int deleteByUserId(@Param("userId") Long userId);
}
