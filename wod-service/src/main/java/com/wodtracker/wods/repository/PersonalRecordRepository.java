package com.wodtracker.wods.repository;

import com.wodtracker.wods.domain.ExerciseType;
import com.wodtracker.wods.domain.PersonalRecord;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PersonalRecordRepository extends JpaRepository<PersonalRecord, Long> {

    List<PersonalRecord> findByUserIdOrderByCreatedAtAscIdAsc(Long userId);

    List<PersonalRecord> findByUserIdAndExerciseOrderByCreatedAtAscIdAsc(Long userId, ExerciseType exercise);

    long countByUserId(Long userId);

    @Query("select p.createdAt from PersonalRecord p where p.userId = :userId and p.createdAt >= :since")
    List<LocalDateTime> findCreatedAtSince(@Param("userId") Long userId, @Param("since") LocalDateTime since);

    @Modifying
    @Query("delete from PersonalRecord p where p.userId = :userId")
    int deleteByUserId(@Param("userId") Long userId);
}
