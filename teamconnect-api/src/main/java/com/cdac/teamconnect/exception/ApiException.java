package com.cdac.teamconnect.exception;

import org.springframework.http.HttpStatus;

/** Base class for all business errors. Each subclass decides its own HTTP status. */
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