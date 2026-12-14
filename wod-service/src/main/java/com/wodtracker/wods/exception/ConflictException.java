package com.wodtracker.wods.exception;

import org.springframework.http.HttpStatus;

/** 409: the operation clashes with the current state (duplicated name, proposal already reviewed...). */
public class ConflictException extends ApiException {

    public ConflictException(String detail) {
        super(HttpStatus.CONFLICT, "Conflicto", detail);
    }
}
