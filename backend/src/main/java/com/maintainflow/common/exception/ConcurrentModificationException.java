package com.maintainflow.common.exception;

import org.springframework.http.HttpStatus;

import com.maintainflow.common.ErrorCode;

/**
 * The record was changed by someone else since the client loaded it (409, NFR-12).
 */
public class ConcurrentModificationException extends ApiException {

    public ConcurrentModificationException() {
        super(HttpStatus.CONFLICT, ErrorCode.CONCURRENT_MODIFICATION,
                "The record was changed by someone else, please reload");
    }
}
