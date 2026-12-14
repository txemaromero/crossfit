package com.wodtracker.users.exception;

import org.springframework.http.HttpStatus;

/** 401 on login. The message never reveals whether the e-mail exists. */
public class InvalidCredentialsException extends ApiException {

    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "Credenciales no válidas", "Email o contraseña incorrectos");
    }
}
