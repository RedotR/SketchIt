package com.drawguess.backend.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Base for exceptions that should be translated into a specific HTTP status
 * by GlobalExceptionHandler, instead of leaking as an opaque 500.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;

    protected ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
