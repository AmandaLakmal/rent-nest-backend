package com.rentnest.rentnest.exception;

/** The AI is switched off, slow or gave no usable answer. Everything else still works. */
public class AiUnavailableException extends RuntimeException {
    public AiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
