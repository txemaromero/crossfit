package com.wodtracker.wods.service;

import com.wodtracker.wods.domain.ExerciseType;
import com.wodtracker.wods.domain.PersonalRecord;
import com.wodtracker.wods.dto.PersonalRecordRequest;
import com.wodtracker.wods.dto.PersonalRecordResponse;
import com.wodtracker.wods.exception.ForbiddenException;
import com.wodtracker.wods.exception.NotFoundException;
import com.wodtracker.wods.mapper.PersonalRecordMapper;
import com.wodtracker.wods.repository.PersonalRecordRepository;
import com.wodtracker.wods.security.AuthenticatedUser;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Personal records (RF-08, HU-06): every logged lift and the best one per exercise. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PersonalRecordService {

    private final PersonalRecordRepository recordRepository;
    private final PersonalRecordMapper recordMapper;
    private final Clock clock;

    /** The caller's lifts, oldest first, optionally for a single exercise (evolution chart). */
    @Transactional(readOnly = true)
    public List<PersonalRecordResponse> list(Long userId, ExerciseType exercise) {
        List<PersonalRecord> records = exercise == null
                ? recordRepository.findByUserIdOrderByCreatedAtAscIdAsc(userId)
                : recordRepository.findByUserIdAndExerciseOrderByCreatedAtAscIdAsc(userId, exercise);
        return records.stream().map(recordMapper::toResponse).toList();
    }

    /** Heaviest lift per exercise, in the order of {@link ExerciseType}; on a tie the earliest one. */
    @Transactional(readOnly = true)
    public List<PersonalRecordResponse> best(Long userId) {
        Map<ExerciseType, PersonalRecord> best = new EnumMap<>(ExerciseType.class);
        for (PersonalRecord record : recordRepository.findByUserIdOrderByCreatedAtAscIdAsc(userId)) {
            best.merge(record.getExercise(), record,
                    (current, candidate) -> candidate.getWeight().compareTo(current.getWeight()) > 0
                            ? candidate : current);
        }
        return best.values().stream()
                .sorted(Comparator.comparing(PersonalRecord::getExercise))
                .map(recordMapper::toResponse)
                .toList();
    }

    @Transactional
    public PersonalRecordResponse create(PersonalRecordRequest request, Long userId) {
        PersonalRecord record = new PersonalRecord();
        record.setUserId(userId);
        record.setExercise(request.exercise());
        record.setWeight(request.weight().setScale(2, RoundingMode.UNNECESSARY));
        record.setCreatedAt(LocalDateTime.now(clock));
        PersonalRecord saved = recordRepository.save(record);
        log.info("User {} logged personal record {}", userId, saved.getId());
        return recordMapper.toResponse(saved);
    }

    @Transactional
    public PersonalRecordResponse update(Long id, PersonalRecordRequest request, AuthenticatedUser user) {
        PersonalRecord record = findOwned(id, user);
        record.setExercise(request.exercise());
        record.setWeight(request.weight().setScale(2, RoundingMode.UNNECESSARY));
        return recordMapper.toResponse(record);
    }

    @Transactional
    public void delete(Long id, AuthenticatedUser user) {
        recordRepository.delete(findOwned(id, user));
        log.info("User {} deleted personal record {}", user.id(), id);
    }

    private PersonalRecord findOwned(Long id, AuthenticatedUser user) {
        PersonalRecord record = recordRepository.findById(id).orElseThrow(() -> NotFoundException.personalRecord(id));
        if (!record.getUserId().equals(user.id())) {
            throw new ForbiddenException("No puedes modificar récords de otros usuarios");
        }
        return record;
    }
}
