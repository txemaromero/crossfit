package com.wodtracker.wods.controller;

import com.wodtracker.wods.dto.BenchmarkRequest;
import com.wodtracker.wods.dto.BenchmarkResponse;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.service.BenchmarkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/benchmarks")
@RequiredArgsConstructor
@Tag(name = "Benchmarks", description = "Catálogo de benchmarks con la mejor marca propia; gestión reservada a ADMIN")
public class BenchmarkController {

    private final BenchmarkService benchmarkService;

    @GetMapping
    @Operation(summary = "Listar benchmarks (por nombre) con mi mejor resultado")
    public List<BenchmarkResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return benchmarkService.list(AuthenticatedUser.from(jwt).id());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de un benchmark con mi mejor resultado")
    public BenchmarkResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return benchmarkService.get(id, AuthenticatedUser.from(jwt).id());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Crear un benchmark (ADMIN)")
    public ResponseEntity<BenchmarkResponse> create(@Valid @RequestBody BenchmarkRequest request) {
        BenchmarkResponse created = benchmarkService.create(request);
        return ResponseEntity.created(URI.create("/api/benchmarks/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Modificar un benchmark (ADMIN)",
            description = "No se puede cambiar el tipo si ya tiene resultados (409)")
    public BenchmarkResponse update(@PathVariable Long id, @Valid @RequestBody BenchmarkRequest request,
                                    @AuthenticationPrincipal Jwt jwt) {
        return benchmarkService.update(id, request, AuthenticatedUser.from(jwt).id());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar un benchmark y sus resultados (ADMIN)")
    public void delete(@PathVariable Long id) {
        benchmarkService.delete(id);
    }
}
