package com.maintainflow.common.exception;

import org.springframework.http.HttpStatus;

import com.maintainflow.common.ErrorCode;

/**
 * Uploaded file is not a JPEG/PNG or is larger than 5 MB (FR-8, NFR-5).
 */
public class InvalidFileException extends ApiException {

    public InvalidFileException(String message) {
        super(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_FILE, message);
    }
}
