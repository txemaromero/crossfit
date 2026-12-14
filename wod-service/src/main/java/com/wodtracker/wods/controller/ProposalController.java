package com.wodtracker.wods.controller;

import com.wodtracker.wods.dto.ProposalRequest;
import com.wodtracker.wods.dto.ProposalResponse;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.service.ProposalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/proposals")
@RequiredArgsConstructor
@Tag(name = "Propuestas de WOD", description = "Propuestas de los atletas para que un administrador las revise")
public class ProposalController {

    private final ProposalService proposalService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Proponer un WOD (queda en estado PENDING)")
    public ProposalResponse create(@Valid @RequestBody ProposalRequest request, @AuthenticationPrincipal Jwt jwt) {
        return proposalService.create(request, AuthenticatedUser.from(jwt).id());
    }

    @GetMapping("/me")
    @Operation(summary = "Mis propuestas y su estado, de la más reciente a la más antigua")
    public List<ProposalResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return proposalService.mine(AuthenticatedUser.from(jwt).id());
    }
}
