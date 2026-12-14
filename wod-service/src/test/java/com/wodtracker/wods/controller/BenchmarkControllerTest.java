package com.wodtracker.wods.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.wodtracker.wods.domain.BenchmarkType;
import com.wodtracker.wods.dto.BenchmarkRequest;
import com.wodtracker.wods.dto.BenchmarkResponse;
import com.wodtracker.wods.dto.BenchmarkResponse.BestResult;
import com.wodtracker.wods.dto.BenchmarkResultResponse;
import com.wodtracker.wods.dto.ResultRequest;
import com.wodtracker.wods.exception.ConflictException;
import com.wodtracker.wods.exception.ForbiddenException;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.service.BenchmarkResultService;
import com.wodtracker.wods.service.BenchmarkService;
import com.wodtracker.wods.support.TestJwt;
import com.wodtracker.wods.support.WebSecurityTestConfig;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest({BenchmarkController.class, BenchmarkResultController.class})
@Import(WebSecurityTestConfig.class)
class BenchmarkControllerTest {

    private static final LocalDateTime WHEN = LocalDateTime.of(2026, 3, 21, 10, 0);
    private static final String BENCHMARK_JSON = """
            {"name":"Nancy","description":"5 rondas: 400 m carrera, 15 OHS","type":"FOR_TIME"}
            """;
    private static final BenchmarkResponse FRAN = new BenchmarkResponse(1L, "Fran", "21-15-9", BenchmarkType.FOR_TIME,
            WHEN, new BestResult(7L, "04:50", 290, WHEN));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BenchmarkService benchmarkService;
    @MockitoBean
    private BenchmarkResultService resultService;

    static Stream<MockHttpServletRequestBuilder> adminEndpoints() {
        return Stream.of(
                post("/api/benchmarks").contentType(MediaType.APPLICATION_JSON).content(BENCHMARK_JSON),
                put("/api/benchmarks/1").contentType(MediaType.APPLICATION_JSON).content(BENCHMARK_JSON),
                delete("/api/benchmarks/1"));
    }

    @ParameterizedTest
    @MethodSource("adminEndpoints")
    void athletesCannotManageBenchmarks(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.with(TestJwt.user(5))).andExpect(status().isForbidden());
        verifyNoInteractions(benchmarkService);
    }

    @Test
    void listIncludesMyBest() throws Exception {
        when(benchmarkService.list(5L)).thenReturn(List.of(FRAN));

        mockMvc.perform(get("/api/benchmarks").with(TestJwt.user(5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Fran"))
                .andExpect(jsonPath("$[0].myBest.result").value("04:50"))
                .andExpect(jsonPath("$[0].myBest.score").value(290));
    }

    @Test
    void listRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/benchmarks")).andExpect(status().isUnauthorized());
    }

    @Test
    void detail() throws Exception {
        when(benchmarkService.get(1L, 5L)).thenReturn(FRAN);

        mockMvc.perform(get("/api/benchmarks/1").with(TestJwt.user(5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("FOR_TIME"));
    }

    @Test
    void adminCreatesBenchmark() throws Exception {
        when(benchmarkService.create(any(BenchmarkRequest.class))).thenReturn(FRAN);

        mockMvc.perform(post("/api/benchmarks").with(TestJwt.admin(1)).contentType(MediaType.APPLICATION_JSON)
                        .content(BENCHMARK_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/benchmarks/1"));
    }

    @Test
    void duplicatedNameReturns409() throws Exception {
        when(benchmarkService.create(any(BenchmarkRequest.class)))
                .thenThrow(new ConflictException("Ya existe un benchmark llamado Nancy"));

        mockMvc.perform(post("/api/benchmarks").with(TestJwt.admin(1)).contentType(MediaType.APPLICATION_JSON)
                        .content(BENCHMARK_JSON))
                .andExpect(status().isConflict());
    }

    @Test
    void createValidatesFields() throws Exception {
        mockMvc.perform(post("/api/benchmarks").with(TestJwt.admin(1)).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.description").exists())
                .andExpect(jsonPath("$.errors.type").exists());
    }

    @Test
    void adminUpdatesAndDeletes() throws Exception {
        when(benchmarkService.update(eq(1L), any(BenchmarkRequest.class), eq(1L))).thenReturn(FRAN);

        mockMvc.perform(put("/api/benchmarks/1").with(TestJwt.admin(1)).contentType(MediaType.APPLICATION_JSON)
                        .content(BENCHMARK_JSON))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/benchmarks/1").with(TestJwt.admin(1))).andExpect(status().isNoContent());
        verify(benchmarkService).delete(1L);
    }

    @Test
    void athleteRegistersAndListsOwnResults() throws Exception {
        BenchmarkResultResponse result = new BenchmarkResultResponse(9L, 1L, "Fran", BenchmarkType.FOR_TIME, "04:50",
                290, WHEN);
        when(resultService.register(1L, new ResultRequest("4:50"), 5L)).thenReturn(result);
        when(resultService.history(1L, 5L)).thenReturn(List.of(result));

        mockMvc.perform(post("/api/benchmarks/1/results").with(TestJwt.user(5))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"result":"4:50"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result").value("04:50"));
        mockMvc.perform(get("/api/benchmarks/1/results/me").with(TestJwt.user(5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].score").value(290));
    }

    @Test
    void benchmarkResultsCanOnlyBeDeletedByTheirOwner() throws Exception {
        doThrow(new ForbiddenException("No puedes eliminar resultados de otros usuarios"))
                .when(resultService).delete(9L, new AuthenticatedUser(6L, false));

        mockMvc.perform(delete("/api/benchmark-results/9").with(TestJwt.user(6))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/benchmark-results/9").with(TestJwt.user(5))).andExpect(status().isNoContent());
        verify(resultService).delete(9L, new AuthenticatedUser(5L, false));
    }
}
