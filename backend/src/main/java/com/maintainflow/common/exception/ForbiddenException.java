package com.maintainflow.common.exception;

import org.springframework.http.HttpStatus;

import com.maintainflow.common.ErrorCode;

/**
 * The user has the right role but does not own the record, for example a technician acting
 * on another technician's work order (403, NFR-3).
 */
public class ForbiddenException extends ApiException {

    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, message);
    }
}
