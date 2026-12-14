package com.wodtracker.wods.controller;

import com.wodtracker.wods.dto.StatsResponse;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "Estadísticas", description = "Resumen de la actividad propia")
public class StatsController {

    private final StatsService statsService;

    @GetMapping("/api/stats/me")
    @Operation(summary = "Totales, actividad semanal de los últimos 30 días y último resultado")
    public StatsResponse mine(@AuthenticationPrincipal Jwt jwt) {
        return statsService.forUser(AuthenticatedUser.from(jwt).id());
    }
}
