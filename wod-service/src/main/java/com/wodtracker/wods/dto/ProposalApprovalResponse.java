package com.wodtracker.wods.dto;

/** Result of approving a proposal: the proposal, now {@code APPROVED}, and the WOD created from it. */
public record ProposalApprovalResponse(ProposalResponse proposal, WodResponse wod) {
}
