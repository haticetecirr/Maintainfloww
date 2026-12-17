package com.maintainflow.common.exception;

import org.springframework.http.HttpStatus;

import com.maintainflow.common.ErrorCode;

/**
 * Assigning an urgent fault would pause a planned work order that the technician has
 * in progress; the supervisor must confirm first (409, FR-26). {@code details} carries
 * the planned work order so the UI can show it in the confirmation dialog.
 */
public class PmConflictException extends ApiException {

    private final transient Object details;

    public PmConflictException(String message, Object details) {
        super(HttpStatus.CONFLICT, ErrorCode.PM_CONFLICT, message);
        this.details = details;
    }

    @Override
    public Object getDetails() {
        return details;
    }
}
