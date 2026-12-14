package com.wodtracker.wods.dto;

import com.wodtracker.wods.domain.ProposalStatus;
import com.wodtracker.wods.domain.WodType;
import java.time.LocalDateTime;

/** {@code userId} identifies the author; the frontend resolves the name with the user list of user-service. */
public record ProposalResponse(Long id, Long userId, String name, String description, WodType type,
                               ProposalStatus status, LocalDateTime createdAt) {
}
