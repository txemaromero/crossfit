package com.wodtracker.wods.exception;

import org.springframework.http.HttpStatus;

/** 403: the resource exists but belongs to another user. */
public class ForbiddenException extends ApiException {

    public ForbiddenException(String detail) {
        super(HttpStatus.FORBIDDEN, "Acceso denegado", detail);
    }
}
