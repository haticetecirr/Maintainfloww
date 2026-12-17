package com.maintainflow.common.exception;

import org.springframework.http.HttpStatus;

import com.maintainflow.common.ErrorCode;

/**
 * The requested record does not exist (404).
 */
public class NotFoundException extends ApiException {

    public NotFoundException(String entity, Object id) {
        super(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, entity + " not found: " + id);
    }
}
