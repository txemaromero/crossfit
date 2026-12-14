package com.wodtracker.wods.controller;

import com.wodtracker.wods.dto.PageResponse;
import com.wodtracker.wods.dto.ResultRequest;
import com.wodtracker.wods.dto.ResultResponse;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.service.ResultService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "Resultados de WOD", description = "Registro e histórico de los resultados propios")
public class ResultController {

    private final ResultService resultService;

    @PostMapping("/api/wods/{wodId}/results")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar mi resultado en un WOD",
            description = "Formato según el tipo: mm:ss (For Time), R+r (AMRAP) o R (EMOM), con ' @ Nkg' opcional")
    public ResultResponse register(@PathVariable Long wodId, @Valid @RequestBody ResultRequest request,
                                   @AuthenticationPrincipal Jwt jwt) {
        return resultService.register(wodId, request, AuthenticatedUser.from(jwt));
    }

    @GetMapping("/api/results/me")
    @Operation(summary = "Mi histórico de resultados, con nombre, tipo y fecha del WOD")
    public PageResponse<ResultResponse> history(
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        return resultService.history(AuthenticatedUser.from(jwt).id(), pageable);
    }

    @PutMapping("/api/results/{id}")
    @Operation(summary = "Editar un resultado propio")
    public ResultResponse update(@PathVariable Long id, @Valid @RequestBody ResultRequest request,
                                 @AuthenticationPrincipal Jwt jwt) {
        return resultService.update(id, request, AuthenticatedUser.from(jwt));
    }

    @DeleteMapping("/api/results/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar un resultado propio")
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        resultService.delete(id, AuthenticatedUser.from(jwt));
    }
}
