package com.example.wallet.adapter.in.web;

import com.example.wallet.config.RequestIdFilter;
import com.example.wallet.domain.exception.DomainException;
import com.example.wallet.domain.exception.EmailAlreadyExistsException;
import com.example.wallet.domain.exception.IdempotencyKeyConflictException;
import com.example.wallet.domain.exception.InvalidCredentialsException;
import com.example.wallet.domain.exception.InvalidRefreshTokenException;
import com.example.wallet.domain.exception.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String ERROR_TYPE_BASE = "https://wallet.example.com/errors/";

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

    @ExceptionHandler({EmailAlreadyExistsException.class, IdempotencyKeyConflictException.class})
    ProblemDetail handleConflict(DomainException ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.CONFLICT,
                ex.getCode().toLowerCase().replace('_', '-'),
                "Conflict",
                ex.getMessage(),
                ex.getCode(),
                request);
    }

    @ExceptionHandler({InvalidCredentialsException.class, InvalidRefreshTokenException.class})
    ProblemDetail handleUnauthorized(DomainException ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.UNAUTHORIZED,
                ex.getCode().toLowerCase().replace('_', '-'),
                "Unauthorized",
                ex.getMessage(),
                ex.getCode(),
                request);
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
