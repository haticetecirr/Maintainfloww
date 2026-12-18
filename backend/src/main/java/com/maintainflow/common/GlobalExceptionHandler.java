package com.maintainflow.common;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.maintainflow.common.ErrorResponse.FieldError;
import com.maintainflow.common.exception.ApiException;
import com.maintainflow.common.exception.ValidationException;

import jakarta.persistence.OptimisticLockException;

/**
 * Turns every exception into the single JSON error format of SDD Section 2.7,
 * so the client never sees a stack trace and always gets a code it can translate.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Business exceptions: each one carries its own status and code. */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApi(ApiException ex) {
        List<FieldError> fieldErrors = List.of();
        // A rule without a field (e.g. "has open work orders") is sent too, so the UI can show its text.
        if (ex instanceof ValidationException ve && (ve.getField() != null || ve.getRule() != null)) {
            fieldErrors = List.of(new FieldError(ve.getField(), ve.getRule(), ve.getMessage()));
        }
        return build(ex.getStatus(), ex.getCode(), ex.getMessage(), fieldErrors, ex.getDetails());
    }

    /** @Valid failed on a request body (NFR-4). */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleInvalidBody(MethodArgumentNotValidException ex) {
        List<FieldError> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new FieldError(e.getField(), e.getCode(), e.getDefaultMessage()))
                .toList();
        return build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                "One or more fields are invalid", fieldErrors, null);
    }

    /** Validation of path or query parameters failed. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleInvalidParameters(HandlerMethodValidationException ex) {
        return badRequest("One or more parameters are invalid");
    }

    /** Body is not valid JSON or contains an unknown enum value. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
        return badRequest("Request body is missing or malformed");
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class})
    public ResponseEntity<ErrorResponse> handleBadParameter(Exception ex) {
        return badRequest(ex.getMessage());
    }

    /** Photo larger than the multipart limit (FR-8). */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleTooLarge(MaxUploadSizeExceededException ex) {
        return build(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_FILE, "File is larger than 5 MB", List.of(), null);
    }

    /** Role check of @PreAuthorize failed (NFR-3). */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        return build(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                "You are not allowed to perform this action", List.of(), null);
    }

    /** Two users changed the same record at the same time (NFR-12). */
    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})
    public ResponseEntity<ErrorResponse> handleOptimisticLock(Exception ex) {
        return build(HttpStatus.CONFLICT, ErrorCode.CONCURRENT_MODIFICATION,
                "The record was changed by someone else, please reload", List.of(), null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Endpoint not found", List.of(), null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, ErrorCode.NOT_FOUND, ex.getMessage(), List.of(), null);
    }

    /** Anything unexpected: log it, but do not leak details to the client. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR,
                "An unexpected error occurred", List.of(), null);
    }

    private ResponseEntity<ErrorResponse> badRequest(String message) {
        return build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, message, List.of(), null);
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, ErrorCode code, String message,
                                                List<FieldError> fieldErrors, Object details) {
        return ResponseEntity.status(status)
                .body(new ErrorResponse(status.value(), code, message, fieldErrors, details));
    }
}
