package com.wodtracker.wods.service;

import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.dto.PageResponse;
import com.wodtracker.wods.dto.ResultSummary;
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
import com.wodtracker.wods.repository.WodSpecifications;
import com.wodtracker.wods.security.AuthenticatedUser;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** WOD catalogue (RF-03, HU-02) and its management by administrators (RF-10/11/12, HU-09/10/11). */
@Slf4j
@Service
@RequiredArgsConstructor
public class WodService {

    static final Set<String> SORTABLE_FIELDS = Set.of("id", "date", "name", "type");

    private final WodRepository wodRepository;
    private final WodResultRepository resultRepository;
    private final WodMapper wodMapper;
    private final ResultMapper resultMapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<WodResponse> list(WodFilter filter, Pageable pageable, AuthenticatedUser user) {
        PageableGuard.requireSortable(pageable, SORTABLE_FIELDS);
        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw new BadRequestException("La fecha 'from' no puede ser posterior a 'to'");
        }
        Page<Wod> page = wodRepository.findAll(WodSpecifications.matching(filter, !user.admin()), pageable);
        Map<Long, ResultSummary> myResults = myResults(user, page.getContent());
        return PageResponse.of(page, wod -> wodMapper.toResponse(wod, myResults.get(wod.getId())));
    }

    /** Approved WODs scheduled for today in the application time zone (may be empty). */
    @Transactional(readOnly = true)
    public List<WodResponse> today(AuthenticatedUser user) {
        List<Wod> wods = wodRepository.findByDateAndApprovedTrueOrderByIdAsc(LocalDate.now(clock));
        Map<Long, ResultSummary> myResults = myResults(user, wods);
        return wods.stream().map(wod -> wodMapper.toResponse(wod, myResults.get(wod.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public WodResponse get(Long id, AuthenticatedUser user) {
        Wod wod = findVisible(id, user);
        return wodMapper.toResponse(wod, myResults(user, List.of(wod)).get(id));
    }

    @Transactional
    public WodResponse create(WodRequest request) {
        Wod wod = wodRepository.save(wodMapper.toEntity(request));
        log.info("WOD {} created for {}", wod.getId(), wod.getDate());
        return wodMapper.toResponse(wod, null);
    }

    @Transactional
    public WodResponse update(Long id, WodRequest request, AuthenticatedUser user) {
        Wod wod = wodRepository.findById(id).orElseThrow(() -> NotFoundException.wod(id));
        if (wod.getType() != request.type() && resultRepository.existsByWodId(id)) {
            throw new ConflictException("No se puede cambiar el tipo de un WOD que ya tiene resultados registrados");
        }
        wodMapper.apply(request, wod);
        return wodMapper.toResponse(wod, myResults(user, List.of(wod)).get(id));
    }

    /** Deletes the WOD; the database removes its results ({@code ON DELETE CASCADE}). */
    @Transactional
    public void delete(Long id) {
        Wod wod = wodRepository.findById(id).orElseThrow(() -> NotFoundException.wod(id));
        wodRepository.delete(wod);
        log.info("WOD {} deleted with its results", id);
    }

    /** The WOD if it exists and the user may see it: athletes only see approved WODs. */
    @Transactional(readOnly = true)
    public Wod findVisible(Long id, AuthenticatedUser user) {
        return wodRepository.findById(id)
                .filter(wod -> wod.isApproved() || user.admin())
                .orElseThrow(() -> NotFoundException.wod(id));
    }

    private Map<Long, ResultSummary> myResults(AuthenticatedUser user, Collection<Wod> wods) {
        if (wods.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = wods.stream().map(Wod::getId).toList();
        return resultRepository.findByUserIdAndWodIdIn(user.id(), ids).stream()
                .collect(Collectors.toMap(result -> result.getWod().getId(), resultMapper::toSummary));
    }
}
