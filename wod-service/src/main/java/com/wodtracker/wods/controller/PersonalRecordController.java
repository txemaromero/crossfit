package com.wodtracker.wods.controller;

import com.wodtracker.wods.domain.ExerciseType;
import com.wodtracker.wods.dto.PersonalRecordRequest;
import com.wodtracker.wods.dto.PersonalRecordResponse;
import com.wodtracker.wods.security.AuthenticatedUser;
import com.wodtracker.wods.service.PersonalRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "Récords personales", description = "Marcas de levantamientos y mejor marca por ejercicio")
public class PersonalRecordController {

    private final PersonalRecordService recordService;

    @GetMapping("/api/exercises")
    @Operation(summary = "Ejercicios disponibles para registrar récords")
    public List<ExerciseType> exercises() {
        return List.of(ExerciseType.values());
    }

    @GetMapping("/api/personal-records/me")
    @Operation(summary = "Mis marcas, de la más antigua a la más reciente, opcionalmente de un ejercicio")
    public List<PersonalRecordResponse> mine(@RequestParam(required = false) ExerciseType exercise,
                                             @AuthenticationPrincipal Jwt jwt) {
        return recordService.list(AuthenticatedUser.from(jwt).id(), exercise);
    }

    @GetMapping("/api/personal-records/me/best")
    @Operation(summary = "Mi mejor marca en cada ejercicio")
    public List<PersonalRecordResponse> best(@AuthenticationPrincipal Jwt jwt) {
        return recordService.best(AuthenticatedUser.from(jwt).id());
    }

    @PostMapping("/api/personal-records")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar una marca")
    public PersonalRecordResponse create(@Valid @RequestBody PersonalRecordRequest request,
                                         @AuthenticationPrincipal Jwt jwt) {
        return recordService.create(request, AuthenticatedUser.from(jwt).id());
    }

    @PutMapping("/api/personal-records/{id}")
    @Operation(summary = "Editar una marca propia")
    public PersonalRecordResponse update(@PathVariable Long id, @Valid @RequestBody PersonalRecordRequest request,
                                         @AuthenticationPrincipal Jwt jwt) {
        return recordService.update(id, request, AuthenticatedUser.from(jwt));
    }

    @DeleteMapping("/api/personal-records/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar una marca propia")
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        recordService.delete(id, AuthenticatedUser.from(jwt));
    }
}
