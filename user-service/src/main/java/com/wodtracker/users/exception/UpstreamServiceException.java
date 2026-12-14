package com.wodtracker.users.exception;

import org.springframework.http.HttpStatus;

/** 502: a call to another microservice failed, so the operation was not completed. */
public class UpstreamServiceException extends ApiException {

    public UpstreamServiceException(String detail, Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, "Error de comunicación entre servicios", detail, cause);
    }
}
