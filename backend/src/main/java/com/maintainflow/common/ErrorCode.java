package com.maintainflow.common;

/**
 * Machine-readable error codes of the API (SDD Section 2.7).
 * The frontend maps each code to a Turkish message.
 */
public enum ErrorCode {
    VALIDATION_ERROR,
    INVALID_FILE,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    INVALID_TRANSITION,
    CONCURRENT_MODIFICATION,
    PM_CONFLICT,
    INTERNAL_ERROR
}
