package com.wodtracker.wods.service;

import com.wodtracker.wods.domain.ProposalStatus;
import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.domain.WodProposal;
import com.wodtracker.wods.dto.ApproveProposalRequest;
import com.wodtracker.wods.dto.PageResponse;
import com.wodtracker.wods.dto.ProposalApprovalResponse;
import com.wodtracker.wods.dto.ProposalRequest;
import com.wodtracker.wods.dto.ProposalResponse;
import com.wodtracker.wods.exception.ConflictException;
import com.wodtracker.wods.exception.NotFoundException;
import com.wodtracker.wods.mapper.ProposalMapper;
import com.wodtracker.wods.mapper.WodMapper;
import com.wodtracker.wods.repository.WodProposalRepository;
import com.wodtracker.wods.repository.WodRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** WOD proposals by athletes (HU-08) and their review by administrators (HU-14, HU-15). */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProposalService {

    static final Set<String> SORTABLE_FIELDS = Set.of("id", "createdAt", "name", "status", "type");

    private final WodProposalRepository proposalRepository;
    private final WodRepository wodRepository;
    private final ProposalMapper proposalMapper;
    private final WodMapper wodMapper;
    private final Clock clock;

    @Transactional
    public ProposalResponse create(ProposalRequest request, Long userId) {
        WodProposal proposal = proposalMapper.toEntity(request, userId);
        proposal.setStatus(ProposalStatus.PENDING);
        proposal.setCreatedAt(LocalDateTime.now(clock));
        WodProposal saved = proposalRepository.save(proposal);
        log.info("User {} submitted proposal {}", userId, saved.getId());
        return proposalMapper.toResponse(saved);
    }

    /** The caller's proposals, newest first. */
    @Transactional(readOnly = true)
    public List<ProposalResponse> mine(Long userId) {
        return proposalRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(proposalMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<ProposalResponse> list(ProposalStatus status, Pageable pageable) {
        PageableGuard.requireSortable(pageable, SORTABLE_FIELDS);
        Page<WodProposal> page = status == null
                ? proposalRepository.findAll(pageable)
                : proposalRepository.findByStatus(status, pageable);
        return PageResponse.of(page, proposalMapper::toResponse);
    }

    /**
     * Approves a pending proposal and, in the same transaction, creates an approved WOD with its name, description
     * and type for {@code request.date()} (today when omitted).
     */
    @Transactional
    public ProposalApprovalResponse approve(Long id, ApproveProposalRequest request) {
        WodProposal proposal = findPendingForUpdate(id);
        LocalDate date = request == null || request.date() == null ? LocalDate.now(clock) : request.date();
        Wod wod = wodRepository.save(proposalMapper.toWod(proposal, date));
        proposal.setStatus(ProposalStatus.APPROVED);
        log.info("Proposal {} approved as WOD {} for {}", id, wod.getId(), date);
        return new ProposalApprovalResponse(proposalMapper.toResponse(proposal), wodMapper.toResponse(wod, null));
    }

    @Transactional
    public ProposalResponse reject(Long id) {
        WodProposal proposal = findPendingForUpdate(id);
        proposal.setStatus(ProposalStatus.REJECTED);
        log.info("Proposal {} rejected", id);
        return proposalMapper.toResponse(proposal);
    }

    private WodProposal findPendingForUpdate(Long id) {
        WodProposal proposal = proposalRepository.findForUpdate(id).orElseThrow(() -> NotFoundException.proposal(id));
        if (proposal.getStatus() != ProposalStatus.PENDING) {
            throw new ConflictException("La propuesta ya fue revisada (estado " + proposal.getStatus() + ")");
        }
        return proposal;
    }
}
