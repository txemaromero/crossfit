package com.wodtracker.wods.domain;

/** The text of a result does not follow the canonical format of its WOD or benchmark type. */
public class InvalidResultException extends IllegalArgumentException {

    public InvalidResultException(String message) {
        super(message);
    }
}
