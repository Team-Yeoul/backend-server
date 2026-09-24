package com.example.metame_backend.global.ai;

public class AnonymizationUnavailableException extends RuntimeException {
    public AnonymizationUnavailableException(String message) {
        super(message);
    }

    public AnonymizationUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
