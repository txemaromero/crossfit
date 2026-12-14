package com.wodtracker.users.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.dto.LoginRequest;
import com.wodtracker.users.dto.LoginResponse;
import com.wodtracker.users.dto.RegisterRequest;
import com.wodtracker.users.dto.UserResponse;
import com.wodtracker.users.exception.ConflictException;
import com.wodtracker.users.exception.EmailNotVerifiedException;
import com.wodtracker.users.exception.InvalidCredentialsException;
import com.wodtracker.users.exception.InvalidVerificationLinkException;
import com.wodtracker.users.service.AuthService;
import com.wodtracker.users.service.EmailVerificationService;
import com.wodtracker.users.support.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@Import(WebSecurityTestConfig.class)
class AuthControllerTest {

    private static final UserResponse ANA =
            new UserResponse(1L, "ana@box.es", "Ana", 60.0, 165.0, Role.USER, false);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private EmailVerificationService emailVerificationService;

    @Test
    void registerIsPublicAndReturns201() throws Exception {
        when(authService.register(any(RegisterRequest.class))).thenReturn(ANA);

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"ana@box.es","password":"secreto123","name":"Ana","weight":60,"height":165}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void registerValidatesEveryField() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"no-es-un-email","password":"corta","name":" ","weight":-3}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Datos no válidos"))
                .andExpect(jsonPath("$.errors.email").value("El email no tiene un formato válido"))
                .andExpect(jsonPath("$.errors.password").value("La contraseña debe tener entre 8 y 72 caracteres"))
                .andExpect(jsonPath("$.errors.name").value("El nombre es obligatorio"))
                .andExpect(jsonPath("$.errors.weight").value("El peso debe ser mayor que 0"));
    }

    @Test
    void registerWithDuplicatedEmailReturns409() throws Exception {
        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new ConflictException("Ya existe una cuenta con el email ana@box.es"));

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"ana@box.es","password":"secreto123","name":"Ana"}
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Ya existe una cuenta con el email ana@box.es"))
                .andExpect(jsonPath("$.instance").value("/api/auth/register"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{\"email\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El cuerpo de la petición falta o no es un JSON válido"));
    }

    @Test
    void wrongFieldTypeIsReportedOnTheField() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"ana@box.es","password":"secreto123","name":"Ana","weight":"mucho"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.weight").value("Valor no válido"));
    }

    @Test
    void unsupportedContentTypeReturns415InSpanish() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.TEXT_PLAIN).content("hola"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.title").value("Tipo de contenido no admitido"));
    }

    @Test
    void loginIsPublicAndReturnsToken() throws Exception {
        when(authService.login(new LoginRequest("ana@box.es", "secreto123")))
                .thenReturn(new LoginResponse("jwt", "Bearer", 28800, ANA));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"ana@box.es","password":"secreto123"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(28800))
                .andExpect(jsonPath("$.user.email").value("ana@box.es"));
    }

    @Test
    void loginWithBadCredentialsReturns401() throws Exception {
        when(authService.login(any(LoginRequest.class))).thenThrow(new InvalidCredentialsException());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"ana@box.es","password":"mala-clave"}
                        """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Credenciales no válidas"))
                .andExpect(jsonPath("$.detail").value("Email o contraseña incorrectos"));
    }

    @Test
    void loginWithUnverifiedEmailReturns403WithItsCode() throws Exception {
        when(authService.login(any(LoginRequest.class))).thenThrow(new EmailNotVerifiedException());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"ana@box.es","password":"secreto123"}
                        """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Email sin confirmar"))
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));
    }

    @Test
    void verifyEmailIsPublicAndReturns204() throws Exception {
        mockMvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON).content("""
                        {"token":"abc-123"}
                        """))
                .andExpect(status().isNoContent());

        verify(emailVerificationService).verify("abc-123");
    }

    @Test
    void verifyEmailWithInvalidLinkReturns400WithItsCode() throws Exception {
        doThrow(new InvalidVerificationLinkException()).when(emailVerificationService).verify("caducado");

        mockMvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON).content("""
                        {"token":"caducado"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Enlace no válido"))
                .andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_LINK"));
    }

    @Test
    void verifyEmailRequiresTheToken() throws Exception {
        mockMvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.token").value("Falta el código del enlace"));
    }

    @Test
    void resendVerificationIsPublicAndAlwaysReturns202() throws Exception {
        mockMvc.perform(post("/api/auth/resend-verification").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"ana@box.es"}
                        """))
                .andExpect(status().isAccepted());

        verify(emailVerificationService).resend("ana@box.es");
    }

    @Test
    void resendVerificationValidatesTheEmail() throws Exception {
        mockMvc.perform(post("/api/auth/resend-verification").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"no-es-un-email"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("El email no tiene un formato válido"));
    }

    @Test
    void unexpectedErrorReturnsGeneric500() throws Exception {
        when(authService.login(any(LoginRequest.class))).thenThrow(new IllegalStateException("boom"));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"ana@box.es","password":"secreto123"}
                        """))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Error interno"))
                .andExpect(jsonPath("$.detail").value(
                        "Se ha producido un error inesperado. Inténtalo de nuevo más tarde"));
    }
}
