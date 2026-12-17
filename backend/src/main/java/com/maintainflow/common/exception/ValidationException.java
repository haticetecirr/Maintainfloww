package com.maintainflow.common.exception;

import org.springframework.http.HttpStatus;

import com.maintainflow.common.ErrorCode;

/**
 * A business validation failed, for example a missing reason or a duplicate username (400).
 * When {@code field} is set, the error is shown next to that form field.
 */
public class ValidationException extends ApiException {

    private final String field;
    private final String rule;

    public ValidationException(String message) {
        this(null, null, message);
    }

    public ValidationException(String field, String rule, String message) {
        super(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, message);
        this.field = field;
        this.rule = rule;
    }

    public String getField() {
        return field;
    }

    public String getRule() {
        return rule;
    }
}
