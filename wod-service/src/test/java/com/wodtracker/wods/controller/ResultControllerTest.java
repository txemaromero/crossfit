package com.wodtracker.wods.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.wodtracker.wods.domain.WodType;
import com.wodtracker.wods.dto.PageResponse;
import com.wodtracker.wods.dto.ResultRequest;
import com.wodtracker.wods.dto.ResultResponse;
import com.wodtracker.wods.exception.BadRequestException;
import com.wodtracker.wods.exception.ConflictException;
import com.wodtracker.wods.exception.ForbiddenException;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.service.ResultService;
import com.wodtracker.wods.support.TestJwt;
import com.wodtracker.wods.support.WebSecurityTestConfig;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ResultController.class)
@Import(WebSecurityTestConfig.class)
class ResultControllerTest {

    private static final AuthenticatedUser ATHLETE = new AuthenticatedUser(5L, false);
    private static final ResultResponse RESULT = new ResultResponse(3L, 1L, "Fran", WodType.FOR_TIME,
            LocalDate.of(2026, 3, 21), "04:05 @ 40kg", LocalDateTime.of(2026, 3, 21, 10, 15));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ResultService resultService;

    @Test
    void athleteRegistersResult() throws Exception {
        when(resultService.register(1L, new ResultRequest("04:05 @ 40kg"), ATHLETE)).thenReturn(RESULT);

        mockMvc.perform(post("/api/wods/1/results").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"result":"04:05 @ 40kg"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.wodName").value("Fran"))
                .andExpect(jsonPath("$.createdAt").value("2026-03-21T10:15:00"));
    }

    @Test
    void registerRequiresResult() throws Exception {
        mockMvc.perform(post("/api/wods/1/results").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.result").value("El resultado es obligatorio"));
    }

    @Test
    void invalidFormatIsReportedOnTheResultField() throws Exception {
        when(resultService.register(eq(1L), any(ResultRequest.class), eq(ATHLETE)))
                .thenThrow(BadRequestException.forField("result", "El resultado de un For Time debe ser un tiempo mm:ss"));

        mockMvc.perform(post("/api/wods/1/results").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"result":"12+5"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.result").value("El resultado de un For Time debe ser un tiempo mm:ss"));
    }

    @Test
    void duplicatedResultReturns409() throws Exception {
        when(resultService.register(eq(1L), any(ResultRequest.class), eq(ATHLETE)))
                .thenThrow(new ConflictException("Ya has registrado un resultado para este WOD"));

        mockMvc.perform(post("/api/wods/1/results").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"result":"04:05"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void historyOfTheCaller() throws Exception {
        when(resultService.history(eq(5L), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(RESULT), 0, 20, 1, 1, true, true));

        mockMvc.perform(get("/api/results/me").with(TestJwt.user(5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].wodType").value("FOR_TIME"))
                .andExpect(jsonPath("$.content[0].wodDate").value("2026-03-21"));
    }

    @Test
    void historyRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/results/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void ownerUpdatesResult() throws Exception {
        when(resultService.update(3L, new ResultRequest("03:59"), ATHLETE)).thenReturn(RESULT);

        mockMvc.perform(put("/api/results/3").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"result":"03:59"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void otherUsersGet403() throws Exception {
        AuthenticatedUser other = new AuthenticatedUser(6L, false);
        doThrow(new ForbiddenException("No puedes modificar resultados de otros usuarios"))
                .when(resultService).delete(3L, other);
        when(resultService.update(3L, new ResultRequest("01:00"), other))
                .thenThrow(new ForbiddenException("No puedes modificar resultados de otros usuarios"));

        mockMvc.perform(delete("/api/results/3").with(TestJwt.user(6)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("No puedes modificar resultados de otros usuarios"));
        mockMvc.perform(put("/api/results/3").with(TestJwt.user(6)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"result":"01:00"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerDeletesResult() throws Exception {
        mockMvc.perform(delete("/api/results/3").with(TestJwt.user(5))).andExpect(status().isNoContent());
        verify(resultService).delete(3L, ATHLETE);
    }
}
