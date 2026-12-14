package com.wodtracker.wods.service;

import com.wodtracker.wods.domain.InvalidResultException;
import com.wodtracker.wods.domain.ResultFormat;
import com.wodtracker.wods.domain.Wod;
import com.wodtracker.wods.domain.WodResult;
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
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Athletes' WOD results (RF-04, RF-05, HU-03) and their history. Only the owner can change a result. */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResultService {

    static final Set<String> SORTABLE_FIELDS = Set.of("id", "createdAt", "wod.date", "wod.name");
    static final String RESULT_FIELD = "result";

    private final WodResultRepository resultRepository;
    private final WodService wodService;
    private final ResultMapper resultMapper;
    private final Clock clock;

    @Transactional
    public ResultResponse register(Long wodId, ResultRequest request, AuthenticatedUser user) {
        Wod wod = wodService.findVisible(wodId, user);
        if (wod.getDate().isAfter(LocalDate.now(clock))) {
            throw new BadRequestException("No puedes registrar un resultado de un WOD programado para una fecha futura");
        }
        if (resultRepository.existsByUserIdAndWodId(user.id(), wodId)) {
            throw new ConflictException(
                    "Ya has registrado un resultado para este WOD. Puedes editarlo desde tu historial");
        }
        WodResult result = new WodResult();
        result.setUserId(user.id());
        result.setWod(wod);
        result.setResult(canonical(wod, request.result()));
        result.setCreatedAt(LocalDateTime.now(clock));
        WodResult saved = resultRepository.save(result);
        log.info("User {} registered result {} for WOD {}", user.id(), saved.getId(), wodId);
        return resultMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<ResultResponse> history(Long userId, Pageable pageable) {
        PageableGuard.requireSortable(pageable, SORTABLE_FIELDS);
        return PageResponse.of(resultRepository.findByUserId(userId, pageable), resultMapper::toResponse);
    }

    @Transactional
    public ResultResponse update(Long id, ResultRequest request, AuthenticatedUser user) {
        WodResult result = findOwned(id, user);
        result.setResult(canonical(result.getWod(), request.result()));
        return resultMapper.toResponse(result);
    }

    @Transactional
    public void delete(Long id, AuthenticatedUser user) {
        resultRepository.delete(findOwned(id, user));
        log.info("User {} deleted result {}", user.id(), id);
    }

    private WodResult findOwned(Long id, AuthenticatedUser user) {
        WodResult result = resultRepository.findWithWodById(id).orElseThrow(() -> NotFoundException.result(id));
        if (!result.getUserId().equals(user.id())) {
            throw new ForbiddenException("No puedes modificar resultados de otros usuarios");
        }
        return result;
    }

    private static String canonical(Wod wod, String text) {
        try {
            return ResultFormat.parse(wod.getType().scoreKind(), text).text();
        } catch (InvalidResultException ex) {
            throw BadRequestException.forField(RESULT_FIELD, ex.getMessage());
        }
    }
}
