package com.wodtracker.wods.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.domain.WodResult;
import com.wodtracker.wods.domain.WodType;
import com.wodtracker.wods.dto.PageResponse;
import com.wodtracker.wods.dto.ResultRequest;
import com.wodtracker.wods.dto.ResultResponse;
import com.wodtracker.wods.exception.BadRequestException;
import com.wodtracker.wods.exception.ConflictException;
import com.wodtracker.wods.exception.ForbiddenException;
import com.wodtracker.wods.exception.NotFoundException;
import com.wodtracker.wods.mapper.ResultMapper;
import com.wodtracker.wods.repository.WodResultRepository;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.support.Fixtures;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class ResultServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-21T09:15:00Z"), ZoneId.of("Europe/Madrid"));
    private static final LocalDate TODAY = LocalDate.of(2026, 3, 21);
    private static final AuthenticatedUser ATHLETE = new AuthenticatedUser(5L, false);
    private static final AuthenticatedUser OTHER = new AuthenticatedUser(6L, false);

    @Mock
    private WodResultRepository resultRepository;
    @Mock
    private WodService wodService;

    private ResultService service;
    private Wod fran;

    @BeforeEach
    void setUp() {
        service = new ResultService(resultRepository, wodService, new ResultMapper(), CLOCK);
        fran = Fixtures.wod(1L, WodType.FOR_TIME, TODAY, true);
    }

    @Test
    void registerStoresCanonicalResultWithLocalTimestamp() {
        when(wodService.findVisible(1L, ATHLETE)).thenReturn(fran);
        when(resultRepository.existsByUserIdAndWodId(5L, 1L)).thenReturn(false);
        when(resultRepository.save(any(WodResult.class))).thenAnswer(invocation -> {
            WodResult saved = invocation.getArgument(0);
            saved.setId(11L);
            return saved;
        });

        ResultResponse response = service.register(1L, new ResultRequest("4:05@40KG"), ATHLETE);

        assertThat(response.id()).isEqualTo(11L);
        assertThat(response.result()).isEqualTo("04:05 @ 40kg");
        assertThat(response.wodName()).isEqualTo("WOD 1");
        assertThat(response.wodType()).isEqualTo(WodType.FOR_TIME);
        assertThat(response.createdAt()).isEqualTo(LocalDateTime.of(2026, 3, 21, 10, 15));
    }

    @Test
    void registerRejectsResultInWrongFormat() {
        when(wodService.findVisible(1L, ATHLETE)).thenReturn(fran);
        ResultRequest request = new ResultRequest("12+5");

        assertThatThrownBy(() -> service.register(1L, request, ATHLETE))
                .isInstanceOfSatisfying(BadRequestException.class,
                        ex -> assertThat(ex.getErrors()).containsKey("result"));
        verify(resultRepository, never()).save(any());
    }

    @Test
    void registerRejectsSecondResultForSameWod() {
        when(wodService.findVisible(1L, ATHLETE)).thenReturn(fran);
        when(resultRepository.existsByUserIdAndWodId(5L, 1L)).thenReturn(true);
        ResultRequest request = new ResultRequest("04:05");

        assertThatThrownBy(() -> service.register(1L, request, ATHLETE)).isInstanceOf(ConflictException.class);
    }

    @Test
    void registerRejectsFutureWod() {
        when(wodService.findVisible(2L, ATHLETE)).thenReturn(Fixtures.wod(2L, WodType.EMOM, TODAY.plusDays(1), true));
        ResultRequest request = new ResultRequest("10");

        assertThatThrownBy(() -> service.register(2L, request, ATHLETE))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("fecha futura");
    }

    @Test
    void historyIsPagedPerUser() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"));
        when(resultRepository.findByUserId(5L, pageable))
                .thenReturn(new PageImpl<>(List.of(Fixtures.result(3L, 5L, fran, "04:05")), pageable, 1));

        PageResponse<ResultResponse> page = service.history(5L, pageable);

        assertThat(page.content()).extracting(ResultResponse::wodDate).containsExactly(TODAY);
        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    void historyRejectsUnknownSortField() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("userId"));

        assertThatThrownBy(() -> service.history(5L, pageable)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void ownerUpdatesResultWithTheFormatOfTheWod() {
        WodResult result = Fixtures.result(3L, 5L, fran, "04:05");
        when(resultRepository.findWithWodById(3L)).thenReturn(Optional.of(result));

        assertThat(service.update(3L, new ResultRequest("3:59"), ATHLETE).result()).isEqualTo("03:59");
        assertThat(result.getResult()).isEqualTo("03:59");
    }

    @Test
    void otherUsersCannotUpdateOrDelete() {
        WodResult result = Fixtures.result(3L, 5L, fran, "04:05");
        when(resultRepository.findWithWodById(3L)).thenReturn(Optional.of(result));
        ResultRequest request = new ResultRequest("01:00");

        assertThatThrownBy(() -> service.update(3L, request, OTHER)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(3L, OTHER)).isInstanceOf(ForbiddenException.class);
        assertThat(result.getResult()).isEqualTo("04:05");
        verify(resultRepository, never()).delete(any());
    }

    @Test
    void ownerDeletesResult() {
        WodResult result = Fixtures.result(3L, 5L, fran, "04:05");
        when(resultRepository.findWithWodById(3L)).thenReturn(Optional.of(result));

        service.delete(3L, ATHLETE);

        verify(resultRepository).delete(result);
    }

    @Test
    void missingResultIsNotFound() {
        when(resultRepository.findWithWodById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99L, ATHLETE)).isInstanceOf(NotFoundException.class);
    }
}
