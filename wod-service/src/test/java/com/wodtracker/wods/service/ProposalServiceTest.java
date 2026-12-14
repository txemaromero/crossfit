package com.wodtracker.wods.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.wodtracker.wods.domain.ProposalStatus;
import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.domain.WodProposal;
import com.wodtracker.wods.domain.WodType;
import com.wodtracker.wods.dto.ApproveProposalRequest;
import com.wodtracker.wods.dto.ProposalApprovalResponse;
import com.wodtracker.wods.dto.ProposalRequest;
import com.wodtracker.wods.dto.ProposalResponse;
import com.wodtracker.wods.exception.BadRequestException;
import com.wodtracker.wods.exception.ConflictException;
import com.wodtracker.wods.exception.NotFoundException;
import com.wodtracker.wods.mapper.ProposalMapper;
import com.wodtracker.wods.mapper.WodMapper;
import com.wodtracker.wods.repository.WodProposalRepository;
import com.wodtracker.wods.repository.WodRepository;
import com.wodtracker.wods.support.Fixtures;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class ProposalServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-21T09:00:00Z"), ZoneId.of("Europe/Madrid"));

    @Mock
    private WodProposalRepository proposalRepository;
    @Mock
    private WodRepository wodRepository;

    private ProposalService service;

    @BeforeEach
    void setUp() {
        service = new ProposalService(proposalRepository, wodRepository, new ProposalMapper(), new WodMapper(),
                CLOCK);
    }

    @Test
    void createStartsPending() {
        when(proposalRepository.save(any(WodProposal.class))).thenAnswer(invocation -> {
            WodProposal saved = invocation.getArgument(0);
            saved.setId(4L);
            return saved;
        });

        ProposalResponse created = service.create(
                new ProposalRequest(" Murph ligero ", "Media Murph\n", WodType.FOR_TIME), 5L);

        assertThat(created.status()).isEqualTo(ProposalStatus.PENDING);
        assertThat(created.userId()).isEqualTo(5L);
        assertThat(created.name()).isEqualTo("Murph ligero");
        assertThat(created.description()).isEqualTo("Media Murph");
        assertThat(created.createdAt()).isEqualTo(LocalDateTime.of(2026, 3, 21, 10, 0));
    }

    @Test
    void mineReturnsOwnProposals() {
        when(proposalRepository.findByUserIdOrderByCreatedAtDescIdDesc(5L))
                .thenReturn(List.of(Fixtures.proposal(2L, 5L, ProposalStatus.REJECTED)));

        assertThat(service.mine(5L)).extracting(ProposalResponse::status).containsExactly(ProposalStatus.REJECTED);
    }

    @Test
    void listFiltersByStatus() {
        Pageable pageable = PageRequest.of(0, 20);
        when(proposalRepository.findByStatus(ProposalStatus.PENDING, pageable))
                .thenReturn(new PageImpl<>(List.of(Fixtures.proposal(1L, 5L, ProposalStatus.PENDING)), pageable, 1));
        when(proposalRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        assertThat(service.list(ProposalStatus.PENDING, pageable).totalElements()).isEqualTo(1);
        assertThat(service.list(null, pageable).content()).isEmpty();
    }

    @Test
    void listRejectsUnknownSortField() {
        Pageable pageable = PageRequest.of(0, 20, Sort.by("userId"));

        assertThatThrownBy(() -> service.list(null, pageable)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void approveCreatesApprovedWodForTodayByDefault() {
        WodProposal proposal = Fixtures.proposal(1L, 5L, ProposalStatus.PENDING);
        when(proposalRepository.findForUpdate(1L)).thenReturn(Optional.of(proposal));
        when(wodRepository.save(any(Wod.class))).thenAnswer(invocation -> {
            Wod saved = invocation.getArgument(0);
            saved.setId(40L);
            return saved;
        });

        ProposalApprovalResponse response = service.approve(1L, null);

        assertThat(proposal.getStatus()).isEqualTo(ProposalStatus.APPROVED);
        assertThat(response.proposal().status()).isEqualTo(ProposalStatus.APPROVED);
        assertThat(response.wod().id()).isEqualTo(40L);
        assertThat(response.wod().date()).isEqualTo(LocalDate.of(2026, 3, 21));
        assertThat(response.wod().approved()).isTrue();
        assertThat(response.wod().name()).isEqualTo(proposal.getName());
        assertThat(response.wod().description()).isEqualTo(proposal.getDescription());
        assertThat(response.wod().type()).isEqualTo(proposal.getType());
    }

    @Test
    void approveUsesRequestedDate() {
        when(proposalRepository.findForUpdate(1L))
                .thenReturn(Optional.of(Fixtures.proposal(1L, 5L, ProposalStatus.PENDING)));
        when(wodRepository.save(any(Wod.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.approve(1L, new ApproveProposalRequest(LocalDate.of(2026, 4, 2)));

        ArgumentCaptor<Wod> wod = ArgumentCaptor.forClass(Wod.class);
        verify(wodRepository).save(wod.capture());
        assertThat(wod.getValue().getDate()).isEqualTo(LocalDate.of(2026, 4, 2));
    }

    @Test
    void reviewedProposalsCannotBeReviewedAgain() {
        when(proposalRepository.findForUpdate(1L))
                .thenReturn(Optional.of(Fixtures.proposal(1L, 5L, ProposalStatus.APPROVED)));
        when(proposalRepository.findForUpdate(2L))
                .thenReturn(Optional.of(Fixtures.proposal(2L, 5L, ProposalStatus.REJECTED)));

        assertThatThrownBy(() -> service.approve(1L, null)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.reject(2L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("REJECTED");
        verify(wodRepository, never()).save(any());
    }

    @Test
    void rejectChangesStatusWithoutCreatingWod() {
        WodProposal proposal = Fixtures.proposal(1L, 5L, ProposalStatus.PENDING);
        when(proposalRepository.findForUpdate(1L)).thenReturn(Optional.of(proposal));

        assertThat(service.reject(1L).status()).isEqualTo(ProposalStatus.REJECTED);
        verify(wodRepository, never()).save(any());
    }

    @Test
    void missingProposalIsNotFound() {
        when(proposalRepository.findForUpdate(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reject(9L)).isInstanceOf(NotFoundException.class);
    }
}
