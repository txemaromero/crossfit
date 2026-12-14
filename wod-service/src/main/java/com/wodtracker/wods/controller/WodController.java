package com.wodtracker.wods.controller;

import com.wodtracker.wods.domain.WodType;
import com.wodtracker.wods.dto.PageResponse;
import com.wodtracker.wods.dto.WodFilter;
import com.wodtracker.wods.dto.WodRequest;
import com.wodtracker.wods.dto.WodResponse;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.service.WodService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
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
@RequestMapping("/api/wods")
@RequiredArgsConstructor
@Tag(name = "WODs", description = "Catálogo de WODs y WOD del día; gestión reservada al rol ADMIN")
public class WodController {

    private final WodService wodService;

    @GetMapping
    @Operation(summary = "Listar WODs con filtros de fecha y tipo",
            description = "Los atletas solo ven los WODs aprobados; los administradores, todos")
    public PageResponse<WodResponse> list(
            @Parameter(description = "Desde (incluida), ISO-8601")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Hasta (incluida), ISO-8601")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) WodType type,
            @ParameterObject @PageableDefault(size = 20, sort = "date", direction = Sort.Direction.DESC)
            Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        return wodService.list(new WodFilter(from, to, type), pageable, AuthenticatedUser.from(jwt));
    }

    @GetMapping("/today")
    @Operation(summary = "WOD(s) aprobados de hoy (zona horaria APP_TIMEZONE)")
    public List<WodResponse> today(@AuthenticationPrincipal Jwt jwt) {
        return wodService.today(AuthenticatedUser.from(jwt));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de un WOD, con el resultado propio si existe")
    public WodResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return wodService.get(id, AuthenticatedUser.from(jwt));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Crear un WOD (ADMIN)")
    public ResponseEntity<WodResponse> create(@Valid @RequestBody WodRequest request) {
        WodResponse created = wodService.create(request);
        return ResponseEntity.created(URI.create("/api/wods/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Modificar un WOD (ADMIN)",
            description = "No se puede cambiar el tipo si ya tiene resultados (409)")
    public WodResponse update(@PathVariable Long id, @Valid @RequestBody WodRequest request,
                              @AuthenticationPrincipal Jwt jwt) {
        return wodService.update(id, request, AuthenticatedUser.from(jwt));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar un WOD y sus resultados (ADMIN)")
    public void delete(@PathVariable Long id) {
        wodService.delete(id);
    }
}
