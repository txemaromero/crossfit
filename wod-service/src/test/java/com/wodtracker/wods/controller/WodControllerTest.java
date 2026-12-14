package com.wodtracker.wods.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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

import com.wodtracker.wods.domain.WodType;
import com.wodtracker.wods.dto.PageResponse;
import com.wodtracker.wods.dto.ResultSummary;
import com.wodtracker.wods.dto.WodFilter;
import com.wodtracker.wods.dto.WodRequest;
import com.wodtracker.wods.dto.WodResponse;
import com.wodtracker.wods.exception.NotFoundException;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.service.WodService;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(WodController.class)
@Import(WebSecurityTestConfig.class)
class WodControllerTest {

    private static final LocalDate DATE = LocalDate.of(2026, 3, 21);
    private static final String WOD_JSON = """
            {"name":"Fran","description":"21-15-9 Thrusters y Pull-ups","type":"FOR_TIME","date":"2026-03-21"}
            """;
    private static final WodResponse FRAN = new WodResponse(1L, "Fran", "21-15-9", WodType.FOR_TIME, DATE, true,
            new ResultSummary(4L, "04:05", LocalDateTime.of(2026, 3, 21, 10, 0)));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WodService wodService;

    static Stream<MockHttpServletRequestBuilder> adminEndpoints() {
        return Stream.of(
                post("/api/wods").contentType(MediaType.APPLICATION_JSON).content(WOD_JSON),
                put("/api/wods/1").contentType(MediaType.APPLICATION_JSON).content(WOD_JSON),
                delete("/api/wods/1"));
    }

    @ParameterizedTest
    @MethodSource("adminEndpoints")
    void athletesCannotManageWods(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.with(TestJwt.user(5)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Acceso denegado"));
        verifyNoInteractions(wodService);
    }

    @Test
    void readingRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/wods/today"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
    }

    @Test
    void listPassesFiltersPaginationAndCaller() throws Exception {
        when(wodService.list(any(WodFilter.class), any(Pageable.class), any(AuthenticatedUser.class)))
                .thenReturn(new PageResponse<>(List.of(FRAN), 0, 20, 1, 1, true, true));

        mockMvc.perform(get("/api/wods").with(TestJwt.user(5))
                        .param("from", "2026-03-01").param("to", "2026-03-31").param("type", "FOR_TIME"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Fran"))
                .andExpect(jsonPath("$.content[0].date").value("2026-03-21"))
                .andExpect(jsonPath("$.content[0].myResult.result").value("04:05"));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(wodService).list(eq(new WodFilter(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31),
                WodType.FOR_TIME)), pageable.capture(), eq(new AuthenticatedUser(5L, false)));
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "date"));
    }

    @Test
    void invalidTypeFilterReturns400() throws Exception {
        mockMvc.perform(get("/api/wods").with(TestJwt.user(5)).param("type", "CHIPPER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El parámetro 'type' tiene un valor no válido"));
    }

    @Test
    void today() throws Exception {
        when(wodService.today(new AuthenticatedUser(5L, false))).thenReturn(List.of(FRAN));

        mockMvc.perform(get("/api/wods/today").with(TestJwt.user(5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("FOR_TIME"));
    }

    @Test
    void getMissingWodReturns404() throws Exception {
        when(wodService.get(9L, new AuthenticatedUser(5L, false))).thenThrow(NotFoundException.wod(9L));

        mockMvc.perform(get("/api/wods/9").with(TestJwt.user(5)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No existe ningún WOD con id 9"));
    }

    @Test
    void adminCreatesWod() throws Exception {
        when(wodService.create(any(WodRequest.class))).thenReturn(FRAN);

        mockMvc.perform(post("/api/wods").with(TestJwt.admin(1)).contentType(MediaType.APPLICATION_JSON)
                        .content(WOD_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/wods/1"));
        verify(wodService).create(new WodRequest("Fran", "21-15-9 Thrusters y Pull-ups", WodType.FOR_TIME, DATE,
                null));
    }

    @Test
    void createValidatesFields() throws Exception {
        mockMvc.perform(post("/api/wods").with(TestJwt.admin(1)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","type":"CHIPPER","date":"2026-03-21"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.type").value("Valor no válido. Valores permitidos: FOR_TIME, AMRAP, EMOM"));

        mockMvc.perform(post("/api/wods").with(TestJwt.admin(1)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","description":" "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("El nombre es obligatorio"))
                .andExpect(jsonPath("$.errors.description").value("La descripción es obligatoria"))
                .andExpect(jsonPath("$.errors.type").value("El tipo es obligatorio"))
                .andExpect(jsonPath("$.errors.date").value("La fecha es obligatoria"));
    }

    @Test
    void adminUpdatesWod() throws Exception {
        when(wodService.update(eq(1L), any(WodRequest.class), eq(new AuthenticatedUser(1L, true)))).thenReturn(FRAN);

        mockMvc.perform(put("/api/wods/1").with(TestJwt.admin(1)).contentType(MediaType.APPLICATION_JSON)
                        .content(WOD_JSON))
                .andExpect(status().isOk());
    }

    @Test
    void adminDeletesWod() throws Exception {
        mockMvc.perform(delete("/api/wods/1").with(TestJwt.admin(1))).andExpect(status().isNoContent());
        verify(wodService).delete(1L);
    }
}
