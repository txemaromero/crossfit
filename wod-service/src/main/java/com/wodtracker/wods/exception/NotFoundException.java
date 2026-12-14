package com.wodtracker.wods.exception;

import org.springframework.http.HttpStatus;

/** 404: the requested resource does not exist (or is not visible to the user). */
public class NotFoundException extends ApiException {

    public NotFoundException(String detail) {
        super(HttpStatus.NOT_FOUND, "Recurso no encontrado", detail);
    }

    public static NotFoundException wod(Long id) {
        return new NotFoundException("No existe ningún WOD con id " + id);
    }

    public static NotFoundException result(Long id) {
        return new NotFoundException("No existe ningún resultado con id " + id);
    }

    public static NotFoundException benchmark(Long id) {
        return new NotFoundException("No existe ningún benchmark con id " + id);
    }

    public static NotFoundException benchmarkResult(Long id) {
        return new NotFoundException("No existe ningún resultado de benchmark con id " + id);
    }

    public static NotFoundException personalRecord(Long id) {
        return new NotFoundException("No existe ningún récord personal con id " + id);
    }

    public static NotFoundException proposal(Long id) {
        return new NotFoundException("No existe ninguna propuesta con id " + id);
    }
}
