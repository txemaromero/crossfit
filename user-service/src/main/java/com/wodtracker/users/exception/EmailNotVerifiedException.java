package com.wodtracker.users.exception;

import org.springframework.http.HttpStatus;

/**
 * 403 on login with the right password but an e-mail that has not been verified yet. Thrown only after the password
 * check, so it reveals nothing to someone who does not know the password.
 */
public class EmailNotVerifiedException extends ApiException {

    public static final String CODE = "EMAIL_NOT_VERIFIED";

    public EmailNotVerifiedException() {
        super(HttpStatus.FORBIDDEN, "Email sin confirmar",
                "Confirma tu email con el enlace que te hemos enviado antes de iniciar sesión");
    }

    @Override
    public String getCode() {
        return CODE;
    }
}
