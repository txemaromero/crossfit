package com.wodtracker.wods.controller;

import com.wodtracker.wods.service.UserDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Internal API called by user-service. Nginx answers 404 to {@code /api/internal/**} from outside. */
@RestController
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Interno", description = "Solo red interna: llamado por user-service al eliminar un usuario")
public class InternalUserDataController {

    private final UserDataService userDataService;

    @DeleteMapping("/api/internal/users/{userId}/data")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar todos los datos de un usuario (ADMIN)")
    public void deleteUserData(@PathVariable Long userId) {
        userDataService.deleteAllFor(userId);
    }
}
