package com.wodtracker.users.controller;

import com.wodtracker.users.dto.LoginRequest;
import com.wodtracker.users.dto.LoginResponse;
import com.wodtracker.users.dto.RegisterRequest;
import com.wodtracker.users.dto.UserResponse;
import com.wodtracker.users.service.AuthService;
import com.wodtracker.users.dto.ResendVerificationRequest;
import com.wodtracker.users.dto.VerifyEmailRequest;
import com.wodtracker.users.service.EmailVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@SecurityRequirements
@Tag(name = "Autenticación", description = "Registro e inicio de sesión (públicos)")
public class AuthController {

    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar un atleta (rol USER) sin confirmar y enviarle el enlace para confirmar el email")
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión con email y contraseña y obtener un JWT",
            description = "403 con code EMAIL_NOT_VERIFIED si la contraseña es correcta pero el email no se ha "
                    + "confirmado")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Confirmar el email con el código del enlace del correo",
            description = "400 con code INVALID_VERIFICATION_LINK si el enlace no existe, ya se ha usado o ha caducado")
    public void verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        emailVerificationService.verify(request.token());
    }

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Enviar un nuevo enlace de confirmación",
            description = "Responde 202 exista o no la cuenta, para no revelar qué emails están registrados")
    public void resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
        emailVerificationService.resend(request.email());
    }
}
