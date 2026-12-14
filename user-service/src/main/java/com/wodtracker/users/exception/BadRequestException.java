package com.wodtracker.users.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** 400: the request is well-formed but not acceptable. Optional per-field messages go to {@code errors}. */
public class BadRequestException extends ApiException {

    private final transient Map<String, String> errors;

    public BadRequestException(String detail) {
        super(HttpStatus.BAD_REQUEST, "Petición incorrecta", detail);
        this.errors = Map.of();
    }

    private BadRequestException(String detail, Map<String, String> errors) {
        super(HttpStatus.BAD_REQUEST, GlobalExceptionHandler.VALIDATION_TITLE, detail);
        this.errors = Map.copyOf(errors);
    }

    /** Error bound to a single request field, shown next to it by the frontend. */
    public static BadRequestException forField(String field, String message) {
        return new BadRequestException(message, Map.of(field, message));
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}
