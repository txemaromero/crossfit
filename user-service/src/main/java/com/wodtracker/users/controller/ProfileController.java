package com.wodtracker.users.controller;

import com.wodtracker.users.dto.ChangePasswordRequest;
import com.wodtracker.users.dto.UpdateProfileRequest;
import com.wodtracker.users.dto.UserResponse;
import com.wodtracker.users.security.CurrentUser;
import com.wodtracker.users.service.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
@Tag(name = "Perfil", description = "Datos del usuario autenticado")
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping
    @Operation(summary = "Consultar el perfil propio")
    public UserResponse getProfile(@AuthenticationPrincipal Jwt jwt) {
        return profileService.getProfile(CurrentUser.id(jwt));
    }

    @PutMapping
    @Operation(summary = "Editar nombre, peso y altura (el email no se modifica)")
    public UserResponse updateProfile(@AuthenticationPrincipal Jwt jwt,
                                      @Valid @RequestBody UpdateProfileRequest request) {
        return profileService.updateProfile(CurrentUser.id(jwt), request);
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cambiar la contraseña verificando la actual")
    public void changePassword(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChangePasswordRequest request) {
        profileService.changePassword(CurrentUser.id(jwt), request);
    }
}
