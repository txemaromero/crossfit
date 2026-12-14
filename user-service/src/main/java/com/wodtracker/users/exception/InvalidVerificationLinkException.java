package com.wodtracker.users.exception;

import org.springframework.http.HttpStatus;

/** 400: the verification link does not exist, has already been used or has expired (indistinguishable on purpose). */
public class InvalidVerificationLinkException extends ApiException {

    public static final String CODE = "INVALID_VERIFICATION_LINK";

    public InvalidVerificationLinkException() {
        super(HttpStatus.BAD_REQUEST, "Enlace no válido",
                "El enlace de confirmación no es válido, ya se ha usado o ha caducado. Pide uno nuevo");
    }

    @Override
    public String getCode() {
        return CODE;
    }
}
