package com.wodtracker.wods.controller;

import com.wodtracker.wods.domain.ProposalStatus;
import com.wodtracker.wods.dto.ApproveProposalRequest;
import com.wodtracker.wods.dto.PageResponse;
import com.wodtracker.wods.dto.ProposalApprovalResponse;
import com.wodtracker.wods.dto.ProposalResponse;
import com.wodtracker.wods.service.ProposalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/proposals")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Administración de propuestas", description = "Revisión de propuestas de WOD (ADMIN)")
public class ProposalAdminController {

    private final ProposalService proposalService;

    @GetMapping
    @Operation(summary = "Listar propuestas paginadas, opcionalmente por estado")
    public PageResponse<ProposalResponse> list(
            @RequestParam(required = false) ProposalStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return proposalService.list(status, pageable);
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Aprobar una propuesta pendiente y crear el WOD correspondiente",
            description = "Cuerpo opcional {\"date\": \"2026-03-21\"}; por defecto, hoy. 409 si no está PENDING")
    public ProposalApprovalResponse approve(@PathVariable Long id,
                                            @RequestBody(required = false) ApproveProposalRequest request) {
        return proposalService.approve(id, request);
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Rechazar una propuesta pendiente", description = "409 si no está PENDING")
    public ProposalResponse reject(@PathVariable Long id) {
        return proposalService.reject(id);
    }
}
