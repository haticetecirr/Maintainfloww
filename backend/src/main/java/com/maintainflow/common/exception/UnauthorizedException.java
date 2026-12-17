package com.maintainflow.common.exception;

import org.springframework.http.HttpStatus;

import com.maintainflow.common.ErrorCode;

/**
 * Wrong credentials or a deactivated account (401).
 */
public class UnauthorizedException extends ApiException {

    public UnauthorizedException(String message) {
        super(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, message);
    }
}
