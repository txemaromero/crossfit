package com.wodtracker.users.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.dto.ChangePasswordRequest;
import com.wodtracker.users.dto.UpdateProfileRequest;
import com.wodtracker.users.dto.UserResponse;
import com.wodtracker.users.exception.BadRequestException;
import com.wodtracker.users.exception.NotFoundException;
import com.wodtracker.users.service.ProfileService;
import com.wodtracker.users.support.TestJwt;
import com.wodtracker.users.support.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProfileController.class)
@Import(WebSecurityTestConfig.class)
class ProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProfileService profileService;

    @Test
    void profileRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("No autenticado"));
    }

    @Test
    void invalidTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer no.es.valido"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getProfileUsesTokenSubject() throws Exception {
        when(profileService.getProfile(5L))
                .thenReturn(new UserResponse(5L, "ana@box.es", "Ana", null, null, Role.USER, true));

        mockMvc.perform(get("/api/users/me").with(TestJwt.user(5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@box.es"));
    }

    @Test
    void getProfileOfDeletedUserReturns404() throws Exception {
        when(profileService.getProfile(5L)).thenThrow(NotFoundException.user(5L));

        mockMvc.perform(get("/api/users/me").with(TestJwt.user(5)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recurso no encontrado"));
    }

    @Test
    void updateProfile() throws Exception {
        when(profileService.updateProfile(eq(5L), any(UpdateProfileRequest.class)))
                .thenReturn(new UserResponse(5L, "ana@box.es", "Ana", 62.0, 166.0, Role.USER, true));

        mockMvc.perform(put("/api/users/me").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ana","weight":62,"height":166}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weight").value(62.0));
        verify(profileService).updateProfile(5L, new UpdateProfileRequest("Ana", 62.0, 166.0));
    }

    @Test
    void updateProfileValidatesRanges() throws Exception {
        mockMvc.perform(put("/api/users/me").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ana","weight":900,"height":0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.weight").value("El peso no puede superar 500 kg"))
                .andExpect(jsonPath("$.errors.height").value("La altura debe ser mayor que 0"));
    }

    @Test
    void changePasswordReturns204() throws Exception {
        mockMvc.perform(put("/api/users/me/password").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"actual123","newPassword":"nueva1234"}
                                """))
                .andExpect(status().isNoContent());
        verify(profileService).changePassword(5L, new ChangePasswordRequest("actual123", "nueva1234"));
    }

    @Test
    void changePasswordWithWrongCurrentPasswordReturnsFieldError() throws Exception {
        doThrow(BadRequestException.forField("currentPassword", "La contraseña actual no es correcta"))
                .when(profileService).changePassword(eq(5L), any(ChangePasswordRequest.class));

        mockMvc.perform(put("/api/users/me/password").with(TestJwt.user(5)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"mala-clave","newPassword":"nueva1234"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Datos no válidos"))
                .andExpect(jsonPath("$.errors.currentPassword").value("La contraseña actual no es correcta"));
    }

    @Test
    void unsupportedMethodReturns405InSpanish() throws Exception {
        mockMvc.perform(delete("/api/users/me").with(TestJwt.user(5)))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.title").value("Método no permitido"))
                .andExpect(jsonPath("$.detail").value("El método HTTP no está permitido en esta ruta"));
    }
}
