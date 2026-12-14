package com.wodtracker.users.dto;

/** Shared validation patterns for request DTOs. */
public final class ValidationPatterns {

    /** Requires a local part, an "@" and a domain with at least one dot (e.g. ana@box.es). */
    public static final String EMAIL = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    private ValidationPatterns() {
    }
}
