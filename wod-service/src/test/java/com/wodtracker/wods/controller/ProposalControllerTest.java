package com.wodtracker.wods.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.wodtracker.wods.domain.ProposalStatus;
import com.wodtracker.wods.domain.WodType;
import com.wodtracker.wods.dto.ApproveProposalRequest;
import com.wodtracker.wods.dto.PageResponse;
import com.wodtracker.wods.dto.ProposalApprovalResponse;
import com.wodtracker.wods.dto.ProposalRequest;
import com.wodtracker.wods.dto.ProposalResponse;
import com.wodtracker.wods.dto.StatsResponse;
import com.wodtracker.wods.dto.WodResponse;
import com.wodtracker.wods.exception.ConflictException;
import com.wodtracker.wods.service.ProposalService;
import com.wodtracker.wods.service.StatsService;
import com.wodtracker.wods.support.TestJwt;
import com.wodtracker.wods.support.WebSecurityTestConfig;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest({ProposalController.class, ProposalAdminController.class, StatsController.class})
@Import(WebSecurityTestConfig.class)
class ProposalControllerTest {

    private static final LocalDateTime WHEN = LocalDateTime.of(2026, 3, 21, 10, 0);
    private static final ProposalResponse PENDING = new ProposalResponse(4L, 5L, "Tabata", "8 rondas", WodType.EMOM,
            ProposalStatus.PENDING, WHEN);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProposalService proposalService;
    @MockitoBean
    private StatsService statsService;

    static Stream<MockHttpServletRequestBuilder> adminEndpoints() {
        return Stream.of(
                get("/api/admin/proposals"),
                post("/api/admin/proposals/4/approve"),
                post("/api/admin/proposals/4/reject"));
    }

    @ParameterizedTest
    @MethodSource("adminEndpoints")
    void athletesCannotReviewProposals(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.with(TestJwt.user(5))).andExpect(status().isForbidden());
        verifyNoInteractions(proposalService);
    }

    @Test
    void athleteProposesWod() throws Exception {
        when(proposalService.create(new ProposalRequest("Tabata", "8 rondas", WodType.EMOM), 5L)).thenReturn(PENDING);

        mockMvc.perform(post("/api/proposals").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Tabata","description":"8 rondas","type":"EMOM"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void proposalIsValidated() throws Exception {
        mockMvc.perform(post("/api/proposals").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" ","type":"EMOM"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("El nombre es obligatorio"))
                .andExpect(jsonPath("$.errors.description").value("La descripción es obligatoria"));
    }

    @Test
    void myProposals() throws Exception {
        when(proposalService.mine(5L)).thenReturn(List.of(PENDING));

        mockMvc.perform(get("/api/proposals/me").with(TestJwt.user(5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Tabata"));
    }

    @Test
    void adminListsByStatusNewestFirst() throws Exception {
        when(proposalService.list(eq(ProposalStatus.PENDING), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(PENDING), 0, 20, 1, 1, true, true));

        mockMvc.perform(get("/api/admin/proposals").with(TestJwt.admin(1)).param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].userId").value(5));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(proposalService).list(eq(ProposalStatus.PENDING), pageable.capture());
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    @Test
    void approveWithoutBodyUsesDefaultDate() throws Exception {
        WodResponse wod = new WodResponse(40L, "Tabata", "8 rondas", WodType.EMOM, LocalDate.of(2026, 3, 21), true,
                null);
        ProposalResponse approved = new ProposalResponse(4L, 5L, "Tabata", "8 rondas", WodType.EMOM,
                ProposalStatus.APPROVED, WHEN);
        when(proposalService.approve(eq(4L), isNull())).thenReturn(new ProposalApprovalResponse(approved, wod));

        mockMvc.perform(post("/api/admin/proposals/4/approve").with(TestJwt.admin(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proposal.status").value("APPROVED"))
                .andExpect(jsonPath("$.wod.id").value(40));
    }

    @Test
    void approveWithDate() throws Exception {
        when(proposalService.approve(4L, new ApproveProposalRequest(LocalDate.of(2026, 4, 2))))
                .thenThrow(new ConflictException("La propuesta ya fue revisada (estado APPROVED)"));

        mockMvc.perform(post("/api/admin/proposals/4/approve").with(TestJwt.admin(1))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"date":"2026-04-02"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La propuesta ya fue revisada (estado APPROVED)"));
    }

    @Test
    void reject() throws Exception {
        when(proposalService.reject(4L)).thenReturn(new ProposalResponse(4L, 5L, "Tabata", "8 rondas", WodType.EMOM,
                ProposalStatus.REJECTED, WHEN));

        mockMvc.perform(post("/api/admin/proposals/4/reject").with(TestJwt.admin(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
    }

    @Test
    void myStats() throws Exception {
        when(statsService.forUser(5L)).thenReturn(new StatsResponse(new StatsResponse.Totals(3, 1, 2),
                List.of(new StatsResponse.WeekActivity(LocalDate.of(2026, 3, 16), 2, 1, 0)),
                new StatsResponse.LastResult("WOD", 1L, "Fran", "FOR_TIME", "04:05", WHEN)));

        mockMvc.perform(get("/api/stats/me").with(TestJwt.user(5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.wodsCompleted").value(3))
                .andExpect(jsonPath("$.weeklyActivity[0].weekStart").value("2026-03-16"))
                .andExpect(jsonPath("$.lastResult.name").value("Fran"));
    }
}
