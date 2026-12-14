package com.wodtracker.wods.repository;

import com.wodtracker.wods.domain.ProposalStatus;
import com.wodtracker.wods.domain.WodProposal;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WodProposalRepository extends JpaRepository<WodProposal, Long> {

    List<WodProposal> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    Page<WodProposal> findByStatus(ProposalStatus status, Pageable pageable);

    /** Locks the row so that two administrators cannot review the same proposal at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from WodProposal p where p.id = :id")
    Optional<WodProposal> findForUpdate(@Param("id") Long id);

    @Modifying
    @Query("delete from WodProposal p where p.userId = :userId")
    int deleteByUserId(@Param("userId") Long userId);
}
