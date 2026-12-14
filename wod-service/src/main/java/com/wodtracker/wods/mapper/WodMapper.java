package com.wodtracker.wods.mapper;

import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.dto.ResultSummary;
import com.wodtracker.wods.dto.WodRequest;
import com.wodtracker.wods.dto.WodResponse;
import org.springframework.stereotype.Component;

@Component
public class WodMapper {

    public WodResponse toResponse(Wod wod, ResultSummary myResult) {
        return new WodResponse(wod.getId(), wod.getName(), wod.getDescription(), wod.getType(), wod.getDate(),
                wod.isApproved(), myResult);
    }

    public Wod toEntity(WodRequest request) {
        Wod wod = new Wod();
        apply(request, wod);
        return wod;
    }

    public void apply(WodRequest request, Wod wod) {
        wod.setName(request.name().trim());
        wod.setDescription(request.description().strip());
        wod.setType(request.type());
        wod.setDate(request.date());
        wod.setApproved(request.approved() == null || request.approved());
    }
}
