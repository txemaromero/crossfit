package com.wodtracker.users.exception;

import org.springframework.http.HttpStatus;

/** Business error translated by {@link GlobalExceptionHandler} into a {@code ProblemDetail} with its status. */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String title;

    protected ApiException(HttpStatus status, String title, String detail) {
        this(status, title, detail, null);
    }

    protected ApiException(HttpStatus status, String title, String detail, Throwable cause) {
        super(detail, cause);
        this.status = status;
        this.title = title;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getTitle() {
        return title;
    }

    /** Machine-readable reason, sent as the {@code code} property of the ProblemDetail; none by default. */
    public String getCode() {
        return null;
    }
}
