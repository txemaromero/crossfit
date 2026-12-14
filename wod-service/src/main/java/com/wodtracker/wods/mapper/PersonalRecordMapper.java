package com.wodtracker.wods.mapper;

import com.wodtracker.wods.domain.PersonalRecord;
import com.wodtracker.wods.dto.PersonalRecordResponse;
import org.springframework.stereotype.Component;

@Component
public class PersonalRecordMapper {

    public PersonalRecordResponse toResponse(PersonalRecord record) {
        return new PersonalRecordResponse(record.getId(), record.getExercise(), record.getWeight(),
                record.getCreatedAt());
    }
}
