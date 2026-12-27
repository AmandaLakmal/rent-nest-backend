package com.rentnest.rentnest.exception;

public class TooManyAttemptsException extends RuntimeException {
    public TooManyAttemptsException() {
        super("Too many attempts. Please wait 15 minutes and try again");
    }

    public TooManyAttemptsException(String message) {
        super(message);
    }
}
