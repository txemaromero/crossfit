package com.wodtracker.wods.controller;

import com.wodtracker.wods.dto.BenchmarkResultResponse;
import com.wodtracker.wods.dto.ResultRequest;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.service.BenchmarkResultService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "Resultados de benchmark", description = "Registro e histórico de mis resultados en benchmarks")
public class BenchmarkResultController {

    private final BenchmarkResultService resultService;

    @PostMapping("/api/benchmarks/{benchmarkId}/results")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar mi resultado en un benchmark",
            description = "Formato según el tipo: mm:ss (For Time), R+r (AMRAP) o R (EMOM), con ' @ Nkg' opcional")
    public BenchmarkResultResponse register(@PathVariable Long benchmarkId, @Valid @RequestBody ResultRequest request,
                                            @AuthenticationPrincipal Jwt jwt) {
        return resultService.register(benchmarkId, request, AuthenticatedUser.from(jwt).id());
    }

    @GetMapping("/api/benchmarks/{benchmarkId}/results/me")
    @Operation(summary = "Mi histórico en un benchmark, del más antiguo al más reciente (para la gráfica)")
    public List<BenchmarkResultResponse> history(@PathVariable Long benchmarkId, @AuthenticationPrincipal Jwt jwt) {
        return resultService.history(benchmarkId, AuthenticatedUser.from(jwt).id());
    }

    @DeleteMapping("/api/benchmark-results/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar un resultado de benchmark propio")
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        resultService.delete(id, AuthenticatedUser.from(jwt));
    }
}
