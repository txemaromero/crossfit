package com.wodtracker.users.exception;

import org.springframework.http.HttpStatus;

/** 409: the operation clashes with the current state (duplicated e-mail, last administrator...). */
public class ConflictException extends ApiException {

    public ConflictException(String detail) {
        super(HttpStatus.CONFLICT, "Conflicto", detail);
    }
}
