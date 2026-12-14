package com.wodtracker.wods.repository;

import com.wodtracker.wods.domain.Wod;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface WodRepository extends JpaRepository<Wod, Long>, JpaSpecificationExecutor<Wod> {

    List<Wod> findByDateAndApprovedTrueOrderByIdAsc(LocalDate date);
}
