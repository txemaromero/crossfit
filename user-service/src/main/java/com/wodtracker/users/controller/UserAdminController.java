package com.wodtracker.users.controller;

import com.wodtracker.users.dto.CreateUserRequest;
import com.wodtracker.users.dto.PageResponse;
import com.wodtracker.users.dto.UpdateUserRequest;
import com.wodtracker.users.dto.UserResponse;
import com.wodtracker.users.security.CurrentUser;
import com.wodtracker.users.service.UserAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Administración de usuarios", description = "Solo para el rol ADMIN")
public class UserAdminController {

    private final UserAdminService userAdminService;

    @GetMapping
    @Operation(summary = "Listar usuarios paginados, con búsqueda por nombre o email")
    public PageResponse<UserResponse> list(
            @Parameter(description = "Texto a buscar en el nombre o el email") @RequestParam(required = false) String q,
            @ParameterObject @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return userAdminService.list(q, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de un usuario")
    public UserResponse get(@PathVariable Long id) {
        return userAdminService.get(id);
    }

    @PostMapping
    @Operation(summary = "Crear un usuario con el rol indicado")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        UserResponse created = userAdminService.create(request);
        return ResponseEntity.created(URI.create("/api/admin/users/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Editar nombre, peso, altura y rol")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request,
                               @AuthenticationPrincipal Jwt jwt) {
        return userAdminService.update(id, request, CurrentUser.id(jwt));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar un usuario y todos sus datos de entrenamiento",
            description = "Llama a wod-service; si falla, el usuario no se elimina y se devuelve 502")
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        userAdminService.delete(id, CurrentUser.id(jwt), jwt.getTokenValue());
    }
}
