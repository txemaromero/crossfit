package com.wodtracker.users.exception;

import org.springframework.http.HttpStatus;

/** 404: the requested resource does not exist. */
public class NotFoundException extends ApiException {

    public NotFoundException(String detail) {
        super(HttpStatus.NOT_FOUND, "Recurso no encontrado", detail);
    }

    public static NotFoundException user(Long id) {
        return new NotFoundException("No existe ningún usuario con id " + id);
    }
}
