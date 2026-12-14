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

import com.wodtracker.wods.domain.ExerciseType;
import com.wodtracker.wods.dto.PersonalRecordRequest;
import com.wodtracker.wods.dto.PersonalRecordResponse;
import com.wodtracker.wods.exception.ForbiddenException;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.service.PersonalRecordService;
import com.wodtracker.wods.support.TestJwt;
import com.wodtracker.wods.support.WebSecurityTestConfig;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PersonalRecordController.class)
@Import(WebSecurityTestConfig.class)
class PersonalRecordControllerTest {

    private static final PersonalRecordResponse SQUAT = new PersonalRecordResponse(3L, ExerciseType.BACK_SQUAT,
            new BigDecimal("120.00"), LocalDateTime.of(2026, 3, 21, 10, 0));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PersonalRecordService recordService;

    @Test
    void exercisesListsEveryType() throws Exception {
        mockMvc.perform(get("/api/exercises").with(TestJwt.user(5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(12))
                .andExpect(jsonPath("$[0]").value("BACK_SQUAT"));
    }

    @Test
    void myRecordsCanBeFilteredByExercise() throws Exception {
        when(recordService.list(5L, ExerciseType.BACK_SQUAT)).thenReturn(List.of(SQUAT));

        mockMvc.perform(get("/api/personal-records/me").with(TestJwt.user(5)).param("exercise", "BACK_SQUAT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].weight").value(120.0));
    }

    @Test
    void bestPerExercise() throws Exception {
        when(recordService.best(5L)).thenReturn(List.of(SQUAT));

        mockMvc.perform(get("/api/personal-records/me/best").with(TestJwt.user(5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].exercise").value("BACK_SQUAT"));
    }

    @Test
    void createRecord() throws Exception {
        when(recordService.create(new PersonalRecordRequest(ExerciseType.BACK_SQUAT, new BigDecimal("120")), 5L))
                .thenReturn(SQUAT);

        mockMvc.perform(post("/api/personal-records").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"exercise":"BACK_SQUAT","weight":120}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(3));
    }

    @Test
    void weightMustBePositiveWithTwoDecimals() throws Exception {
        mockMvc.perform(post("/api/personal-records").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"exercise":"BACK_SQUAT","weight":0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.weight").value("El peso debe ser mayor que 0"));
        mockMvc.perform(post("/api/personal-records").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"exercise":"BACK_SQUAT","weight":100.555}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.weight").value("El peso admite como máximo 2 decimales"));
        mockMvc.perform(post("/api/personal-records").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"exercise":"CURL","weight":20}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.exercise").exists());
    }

    @Test
    void ownerUpdatesAndDeletes() throws Exception {
        when(recordService.update(eq(3L), any(PersonalRecordRequest.class), eq(new AuthenticatedUser(5L, false))))
                .thenReturn(SQUAT);

        mockMvc.perform(put("/api/personal-records/3").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"exercise":"BACK_SQUAT","weight":121}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/personal-records/3").with(TestJwt.user(5))).andExpect(status().isNoContent());
        verify(recordService).delete(3L, new AuthenticatedUser(5L, false));
    }

    @Test
    void otherUsersGet403() throws Exception {
        doThrow(new ForbiddenException("No puedes modificar récords de otros usuarios"))
                .when(recordService).delete(3L, new AuthenticatedUser(6L, false));

        mockMvc.perform(delete("/api/personal-records/3").with(TestJwt.user(6)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("No puedes modificar récords de otros usuarios"));
    }
}
