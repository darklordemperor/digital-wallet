package com.example.wallet.adapter.in.web;

import com.example.wallet.config.RequestIdFilter;
import com.example.wallet.domain.exception.AccountLockedException;
import com.example.wallet.domain.exception.AliasAlreadyLinkedException;
import com.example.wallet.domain.exception.DomainException;
import com.example.wallet.domain.exception.EmailAlreadyExistsException;
import com.example.wallet.domain.exception.IdempotencyKeyConflictException;
import com.example.wallet.domain.exception.InvalidCredentialsException;
import com.example.wallet.domain.exception.InvalidMfaChallengeException;
import com.example.wallet.domain.exception.InvalidRefreshTokenException;
import com.example.wallet.domain.exception.MfaException;
import com.example.wallet.domain.exception.ResourceNotFoundException;
import com.example.wallet.domain.exception.TransferAlreadyReversedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String ERROR_TYPE_BASE = "https://wallet.example.com/errors/";

    private final Clock clock;

    public GlobalExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        ProblemDetail detail = buildProblem(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Validation Failed",
                "One or more fields are invalid.",
                "VALIDATION_ERROR",
                request);
        detail.setProperty("errors", fieldErrors);
        return detail;
    }

    @ExceptionHandler({
        ConstraintViolationException.class,
        IllegalArgumentException.class,
        MethodArgumentTypeMismatchException.class
    })
    ProblemDetail handleBadRequest(Exception ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Validation Failed",
                ex.getMessage(),
                "VALIDATION_ERROR",
                request);
    }

    // Malformed JSON or an unknown enum value. The parser message can expose class names, so keep it generic.
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail handleUnreadableBody(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Validation Failed",
                "Request body is malformed or contains an unsupported value.",
                "VALIDATION_ERROR",
                request);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ProblemDetail handleMissingHeader(MissingRequestHeaderException ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "missing-header",
                "Missing Request Header",
                "Required header '" + ex.getHeaderName() + "' is missing.",
                "MISSING_HEADER",
                request);
    }

    @ExceptionHandler({
        EmailAlreadyExistsException.class,
        IdempotencyKeyConflictException.class,
        AliasAlreadyLinkedException.class,
        TransferAlreadyReversedException.class
    })
    ProblemDetail handleConflict(DomainException ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.CONFLICT,
                ex.getCode().toLowerCase().replace('_', '-'),
                "Conflict",
                ex.getMessage(),
                ex.getCode(),
                request);
    }

    @ExceptionHandler(MfaException.class)
    ProblemDetail handleMfa(MfaException ex, HttpServletRequest request) {
        // 403, not 401: the session is fine, the action needs a one-time code (the client must not refresh tokens).
        return buildProblem(
                HttpStatus.FORBIDDEN,
                ex.getCode().toLowerCase().replace('_', '-'),
                "One-Time Code Required",
                ex.getMessage(),
                ex.getCode(),
                request);
    }

    @ExceptionHandler({
        InvalidCredentialsException.class,
        InvalidRefreshTokenException.class,
        InvalidMfaChallengeException.class
    })
    ProblemDetail handleUnauthorized(DomainException ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.UNAUTHORIZED,
                ex.getCode().toLowerCase().replace('_', '-'),
                "Unauthorized",
                ex.getMessage(),
                ex.getCode(),
                request);
    }

    @ExceptionHandler(AccountLockedException.class)
    ResponseEntity<ProblemDetail> handleLocked(AccountLockedException ex, HttpServletRequest request) {
        long retryAfter = Math.max(
                1, Duration.between(Instant.now(clock), ex.getLockedUntil()).toSeconds());
        ProblemDetail detail = buildProblem(
                HttpStatus.LOCKED, "account-locked", "Account Locked", ex.getMessage(), ex.getCode(), request);
        return ResponseEntity.status(HttpStatus.LOCKED)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter))
                .body(detail);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    ProblemDetail handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.NOT_FOUND,
                ex.getCode().toLowerCase().replace('_', '-'),
                "Resource Not Found",
                ex.getMessage(),
                ex.getCode(),
                request);
    }

    @ExceptionHandler(DomainException.class)
    ProblemDetail handleDomain(DomainException ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                ex.getCode().toLowerCase().replace('_', '-'),
                "Domain Rule Violation",
                ex.getMessage(),
                ex.getCode(),
                request);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "internal-error",
                "Internal Server Error",
                "An unexpected error occurred.",
                "INTERNAL_ERROR",
                request);
    }

    private ProblemDetail buildProblem(
            HttpStatus status,
            String slug,
            String title,
            String detailMessage,
            String code,
            HttpServletRequest request) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, detailMessage);
        detail.setType(URI.create(ERROR_TYPE_BASE + slug));
        detail.setTitle(title);
        detail.setInstance(URI.create(request.getRequestURI()));
        detail.setProperty("code", code);
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        if (requestId != null) {
            detail.setProperty("requestId", requestId);
        }
        return detail;
    }
}
