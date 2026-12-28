package com.rentnest.rentnest.exception;

public class LoginFailedException extends RuntimeException {
    public LoginFailedException() {
        super("The email or password is not correct");
    }

    public LoginFailedException(String message) {
        super(message);
    }
}
