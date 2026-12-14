package com.wodtracker.wods.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.wodtracker.wods.domain.ExerciseType;
import com.wodtracker.wods.domain.PersonalRecord;
import com.wodtracker.wods.dto.PersonalRecordRequest;
import com.wodtracker.wods.dto.PersonalRecordResponse;
import com.wodtracker.wods.exception.ForbiddenException;
import com.wodtracker.wods.exception.NotFoundException;
import com.wodtracker.wods.mapper.PersonalRecordMapper;
import com.wodtracker.wods.repository.PersonalRecordRepository;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.support.Fixtures;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PersonalRecordServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-21T09:00:00Z"), ZoneId.of("Europe/Madrid"));
    private static final LocalDateTime DAY = LocalDateTime.of(2026, 3, 1, 19, 0);
    private static final AuthenticatedUser ATHLETE = new AuthenticatedUser(5L, false);

    @Mock
    private PersonalRecordRepository recordRepository;

    private PersonalRecordService service;

    @BeforeEach
    void setUp() {
        service = new PersonalRecordService(recordRepository, new PersonalRecordMapper(), CLOCK);
    }

    @Test
    void listCanBeFilteredByExercise() {
        when(recordRepository.findByUserIdAndExerciseOrderByCreatedAtAscIdAsc(5L, ExerciseType.SNATCH))
                .thenReturn(List.of(Fixtures.record(1L, 5L, ExerciseType.SNATCH, "60.00", DAY)));
        when(recordRepository.findByUserIdOrderByCreatedAtAscIdAsc(5L)).thenReturn(List.of());

        assertThat(service.list(5L, ExerciseType.SNATCH)).singleElement()
                .extracting(PersonalRecordResponse::weight).isEqualTo(new BigDecimal("60.00"));
        assertThat(service.list(5L, null)).isEmpty();
    }

    @Test
    void bestKeepsHeaviestLiftPerExerciseInEnumOrder() {
        when(recordRepository.findByUserIdOrderByCreatedAtAscIdAsc(5L)).thenReturn(List.of(
                Fixtures.record(1L, 5L, ExerciseType.SNATCH, "60.00", DAY),
                Fixtures.record(2L, 5L, ExerciseType.BACK_SQUAT, "110.00", DAY),
                Fixtures.record(3L, 5L, ExerciseType.BACK_SQUAT, "120.00", DAY.plusDays(5)),
                Fixtures.record(4L, 5L, ExerciseType.BACK_SQUAT, "120.0", DAY.plusDays(9)),
                Fixtures.record(5L, 5L, ExerciseType.SNATCH, "55.00", DAY.plusDays(9))));

        List<PersonalRecordResponse> best = service.best(5L);

        assertThat(best).extracting(PersonalRecordResponse::exercise)
                .containsExactly(ExerciseType.BACK_SQUAT, ExerciseType.SNATCH);
        assertThat(best).extracting(PersonalRecordResponse::id).containsExactly(3L, 1L);
    }

    @Test
    void createStoresWeightWithTwoDecimals() {
        when(recordRepository.save(any(PersonalRecord.class))).thenAnswer(invocation -> {
            PersonalRecord saved = invocation.getArgument(0);
            saved.setId(7L);
            return saved;
        });

        PersonalRecordResponse created = service.create(
                new PersonalRecordRequest(ExerciseType.DEADLIFT, new BigDecimal("152.5")), 5L);

        assertThat(created.weight()).isEqualTo(new BigDecimal("152.50"));
        assertThat(created.createdAt()).isEqualTo(LocalDateTime.of(2026, 3, 21, 10, 0));
    }

    @Test
    void ownerUpdatesRecord() {
        PersonalRecord record = Fixtures.record(1L, 5L, ExerciseType.CLEAN, "80.00", DAY);
        when(recordRepository.findById(1L)).thenReturn(Optional.of(record));

        PersonalRecordResponse updated = service.update(1L,
                new PersonalRecordRequest(ExerciseType.CLEAN_AND_JERK, new BigDecimal("82")), ATHLETE);

        assertThat(updated.exercise()).isEqualTo(ExerciseType.CLEAN_AND_JERK);
        assertThat(updated.weight()).isEqualTo(new BigDecimal("82.00"));
    }

    @Test
    void otherUsersCannotChangeRecords() {
        PersonalRecord record = Fixtures.record(1L, 5L, ExerciseType.CLEAN, "80.00", DAY);
        when(recordRepository.findById(1L)).thenReturn(Optional.of(record));
        AuthenticatedUser other = new AuthenticatedUser(6L, false);
        PersonalRecordRequest request = new PersonalRecordRequest(ExerciseType.CLEAN, BigDecimal.TEN);

        assertThatThrownBy(() -> service.update(1L, request, other)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(1L, other)).isInstanceOf(ForbiddenException.class);
        verify(recordRepository, never()).delete(any());
    }

    @Test
    void ownerDeletesRecord() {
        PersonalRecord record = Fixtures.record(1L, 5L, ExerciseType.CLEAN, "80.00", DAY);
        when(recordRepository.findById(1L)).thenReturn(Optional.of(record));

        service.delete(1L, ATHLETE);

        verify(recordRepository).delete(record);
    }

    @Test
    void missingRecordIsNotFound() {
        when(recordRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(9L, ATHLETE)).isInstanceOf(NotFoundException.class);
    }
}
