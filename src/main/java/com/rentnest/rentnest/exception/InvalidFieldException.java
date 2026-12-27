package com.rentnest.rentnest.exception;

import lombok.Getter;

/** A form field that passed simple validation but breaks a rule checked in a service. */
@Getter
public class InvalidFieldException extends RuntimeException {
    private final String field;

    public InvalidFieldException(String field, String message) {
        super(message);
        this.field = field;
    }
}
