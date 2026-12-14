package com.wodtracker.wods.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.domain.WodType;
import com.wodtracker.wods.dto.PageResponse;
import com.wodtracker.wods.dto.WodFilter;
import com.wodtracker.wods.dto.WodRequest;
import com.wodtracker.wods.dto.WodResponse;
import com.wodtracker.wods.exception.BadRequestException;
import com.wodtracker.wods.exception.ConflictException;
import com.wodtracker.wods.exception.NotFoundException;
import com.wodtracker.wods.mapper.ResultMapper;
import com.wodtracker.wods.mapper.WodMapper;
import com.wodtracker.wods.repository.WodRepository;
import com.wodtracker.wods.repository.WodResultRepository;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.support.Fixtures;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class WodServiceTest {

    /** 23:30 UTC on 20 March is already 21 March in Madrid. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-20T23:30:00Z"), ZoneId.of("Europe/Madrid"));
    private static final LocalDate TODAY = LocalDate.of(2026, 3, 21);
    private static final AuthenticatedUser ATHLETE = new AuthenticatedUser(5L, false);
    private static final AuthenticatedUser ADMIN = new AuthenticatedUser(1L, true);

    @Mock
    private WodRepository wodRepository;
    @Mock
    private WodResultRepository resultRepository;

    private WodService service;

    @BeforeEach
    void setUp() {
        service = new WodService(wodRepository, resultRepository, new WodMapper(), new ResultMapper(), CLOCK);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listIncludesOwnResultOfEachWod() {
        Wod fran = Fixtures.wod(1L, WodType.FOR_TIME, TODAY, true);
        Wod cindy = Fixtures.wod(2L, WodType.AMRAP, TODAY.minusDays(1), true);
        Pageable pageable = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "date"));
        when(wodRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(fran, cindy), pageable, 2));
        when(resultRepository.findByUserIdAndWodIdIn(5L, List.of(1L, 2L)))
                .thenReturn(List.of(Fixtures.result(9L, 5L, cindy, "12+5")));

        PageResponse<WodResponse> page = service.list(new WodFilter(null, null, null), pageable, ATHLETE);

        assertThat(page.content()).hasSize(2);
        assertThat(page.content().get(0).myResult()).isNull();
        assertThat(page.content().get(1).myResult().result()).isEqualTo("12+5");
    }

    @Test
    void listRejectsInvertedDateRange() {
        WodFilter filter = new WodFilter(TODAY, TODAY.minusDays(1), null);
        Pageable pageable = PageRequest.of(0, 20);

        assertThatThrownBy(() -> service.list(filter, pageable, ATHLETE))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("posterior");
    }

    @Test
    void listRejectsUnknownSortField() {
        Pageable pageable = PageRequest.of(0, 20, Sort.by("description"));

        assertThatThrownBy(() -> service.list(new WodFilter(null, null, null), pageable, ATHLETE))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("date, id, name, type");
    }

    @Test
    void todayUsesApplicationTimeZone() {
        Wod fran = Fixtures.wod(1L, WodType.FOR_TIME, TODAY, true);
        when(wodRepository.findByDateAndApprovedTrueOrderByIdAsc(TODAY)).thenReturn(List.of(fran));
        when(resultRepository.findByUserIdAndWodIdIn(5L, List.of(1L)))
                .thenReturn(List.of(Fixtures.result(3L, 5L, fran, "04:10")));

        List<WodResponse> today = service.today(ATHLETE);

        assertThat(today).singleElement().satisfies(wod -> {
            assertThat(wod.date()).isEqualTo(TODAY);
            assertThat(wod.myResult().id()).isEqualTo(3L);
        });
    }

    @Test
    void todayWithoutWodsIsEmpty() {
        when(wodRepository.findByDateAndApprovedTrueOrderByIdAsc(TODAY)).thenReturn(List.of());

        assertThat(service.today(ATHLETE)).isEmpty();
        verify(resultRepository, never()).findByUserIdAndWodIdIn(anyLong(), any());
    }

    @Test
    void athletesCannotSeeUnapprovedWods() {
        when(wodRepository.findById(4L)).thenReturn(Optional.of(Fixtures.wod(4L, WodType.EMOM, TODAY, false)));

        assertThatThrownBy(() -> service.get(4L, ATHLETE)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void adminsSeeUnapprovedWods() {
        when(wodRepository.findById(4L)).thenReturn(Optional.of(Fixtures.wod(4L, WodType.EMOM, TODAY, false)));

        WodResponse wod = service.get(4L, ADMIN);

        assertThat(wod.approved()).isFalse();
        assertThat(wod.myResult()).isNull();
    }

    @Test
    void createTrimsAndDefaultsToApproved() {
        when(wodRepository.save(any(Wod.class))).thenAnswer(invocation -> {
            Wod saved = invocation.getArgument(0);
            saved.setId(7L);
            return saved;
        });

        WodResponse created = service.create(
                new WodRequest("  Fran ", "21-15-9\nThrusters\n", WodType.FOR_TIME, TODAY, null));

        assertThat(created.id()).isEqualTo(7L);
        assertThat(created.name()).isEqualTo("Fran");
        assertThat(created.description()).isEqualTo("21-15-9\nThrusters");
        assertThat(created.approved()).isTrue();
    }

    @Test
    void updateChangesEveryField() {
        Wod wod = Fixtures.wod(1L, WodType.FOR_TIME, TODAY, true);
        when(wodRepository.findById(1L)).thenReturn(Optional.of(wod));

        WodResponse updated = service.update(1L,
                new WodRequest("Fran", "Nueva", WodType.FOR_TIME, TODAY.plusDays(1), false), ADMIN);

        assertThat(updated.description()).isEqualTo("Nueva");
        assertThat(updated.date()).isEqualTo(TODAY.plusDays(1));
        assertThat(updated.approved()).isFalse();
    }

    @Test
    void updateCannotChangeTypeWhenResultsExist() {
        when(wodRepository.findById(1L)).thenReturn(Optional.of(Fixtures.wod(1L, WodType.FOR_TIME, TODAY, true)));
        when(resultRepository.existsByWodId(1L)).thenReturn(true);
        WodRequest request = new WodRequest("Fran", "21-15-9", WodType.AMRAP, TODAY, true);

        assertThatThrownBy(() -> service.update(1L, request, ADMIN)).isInstanceOf(ConflictException.class);
    }

    @Test
    void updateChangesTypeWhenThereAreNoResults() {
        when(wodRepository.findById(1L)).thenReturn(Optional.of(Fixtures.wod(1L, WodType.FOR_TIME, TODAY, true)));
        when(resultRepository.existsByWodId(1L)).thenReturn(false);

        assertThat(service.update(1L, new WodRequest("Fran", "21-15-9", WodType.AMRAP, TODAY, true), ADMIN).type())
                .isEqualTo(WodType.AMRAP);
    }

    @Test
    void updateMissingWodFails() {
        WodRequest request = new WodRequest("Fran", "21-15-9", WodType.AMRAP, TODAY, true);
        when(wodRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(9L, request, ADMIN)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void deleteRemovesWod() {
        Wod wod = Fixtures.wod(1L, WodType.FOR_TIME, TODAY, true);
        when(wodRepository.findById(1L)).thenReturn(Optional.of(wod));

        service.delete(1L);

        ArgumentCaptor<Wod> captor = ArgumentCaptor.forClass(Wod.class);
        verify(wodRepository).delete(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(1L);
    }

    @Test
    void deleteMissingWodFails() {
        when(wodRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(9L)).isInstanceOf(NotFoundException.class);
    }
}
