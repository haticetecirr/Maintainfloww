package com.maintainflow.common.exception;

import org.springframework.http.HttpStatus;

import com.maintainflow.common.ErrorCode;

/**
 * The action is not allowed from the work order's current status (409, FR-17).
 */
public class InvalidTransitionException extends ApiException {

    public InvalidTransitionException(String message) {
        super(HttpStatus.CONFLICT, ErrorCode.INVALID_TRANSITION, message);
    }
}
