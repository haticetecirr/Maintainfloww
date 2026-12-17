package com.maintainflow.common;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * The single JSON error format of the API (SDD Section 2.7):
 * { "status", "code", "message", "fieldErrors": [...] }.
 * {@code details} is only filled when the client needs extra data, for example the
 * planned work order that a PM_CONFLICT refers to.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(int status, ErrorCode code, String message, List<FieldError> fieldErrors, Object details) {

    /**
     * One invalid request field. {@code code} names the broken rule (for example NotBlank,
     * Size or Duplicate) so that the frontend can show a Turkish text for it.
     */
    public record FieldError(String field, String code, String message) {
    }

    public static ErrorResponse of(int status, ErrorCode code, String message) {
        return new ErrorResponse(status, code, message, List.of(), null);
    }
}
