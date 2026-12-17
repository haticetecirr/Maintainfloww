package com.maintainflow.common.exception;

import org.springframework.http.HttpStatus;

import com.maintainflow.common.ErrorCode;

/**
 * Base class of all business exceptions. Each subclass fixes its HTTP status and error code,
 * and GlobalExceptionHandler turns it into an ErrorResponse.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final ErrorCode code;

    protected ApiException(HttpStatus status, ErrorCode code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public ErrorCode getCode() {
        return code;
    }

    /** Optional extra data for the client; null by default. */
    public Object getDetails() {
        return null;
    }
}
