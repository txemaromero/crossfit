package com.wodtracker.wods.mapper;

import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.domain.WodResult;
import com.wodtracker.wods.dto.ResultResponse;
import com.wodtracker.wods.dto.ResultSummary;
import org.springframework.stereotype.Component;

@Component
public class ResultMapper {

    public ResultResponse toResponse(WodResult result) {
        Wod wod = result.getWod();
        return new ResultResponse(result.getId(), wod.getId(), wod.getName(), wod.getType(), wod.getDate(),
                result.getResult(), result.getCreatedAt());
    }

    public ResultSummary toSummary(WodResult result) {
        return new ResultSummary(result.getId(), result.getResult(), result.getCreatedAt());
    }
}
