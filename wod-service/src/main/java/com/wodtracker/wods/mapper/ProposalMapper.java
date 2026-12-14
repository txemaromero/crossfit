package com.wodtracker.wods.mapper;

import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.domain.WodProposal;
import com.wodtracker.wods.dto.ProposalRequest;
import com.wodtracker.wods.dto.ProposalResponse;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

@Component
public class ProposalMapper {

    public ProposalResponse toResponse(WodProposal proposal) {
        return new ProposalResponse(proposal.getId(), proposal.getUserId(), proposal.getName(),
                proposal.getDescription(), proposal.getType(), proposal.getStatus(), proposal.getCreatedAt());
    }

    public WodProposal toEntity(ProposalRequest request, Long userId) {
        WodProposal proposal = new WodProposal();
        proposal.setUserId(userId);
        proposal.setName(request.name().trim());
        proposal.setDescription(request.description().strip());
        proposal.setType(request.type());
        return proposal;
    }

    /** Approved WOD with the name, description and type of the proposal. */
    public Wod toWod(WodProposal proposal, LocalDate date) {
        Wod wod = new Wod();
        wod.setName(proposal.getName());
        wod.setDescription(proposal.getDescription());
        wod.setType(proposal.getType());
        wod.setDate(date);
        wod.setApproved(true);
        return wod;
    }
}
