package com.example.wallet.config.web;

import com.example.wallet.identity.api.InvalidCredentialsException;
import com.example.wallet.identity.api.MfaException;
import com.example.wallet.identity.domain.exception.AccountLockedException;
import com.example.wallet.identity.domain.exception.EmailAlreadyExistsException;
import com.example.wallet.identity.domain.exception.InvalidMfaChallengeException;
import com.example.wallet.identity.domain.exception.InvalidRefreshTokenException;
import com.example.wallet.recipient.domain.exception.AliasAlreadyLinkedException;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.exception.DomainException;
import com.example.wallet.shared.domain.exception.IdempotencyKeyConflictException;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.transfer.domain.exception.TransferAlreadyReversedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String ERROR_TYPE_BASE = "https://wallet.example.com/errors/";
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    static final long DATABASE_RETRY_AFTER_SECONDS = 5;
    static final long BUSY_RETRY_AFTER_SECONDS = 1;
    /** lock_not_available, query_canceled (statement_timeout), deadlock_detected, serialization_failure. */
    static final Set<String> TRANSIENT_SQL_STATES = Set.of("55P03", "57014", "40P01", "40001");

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

    // Messages of explicit validations are written for the client.
    @ExceptionHandler({ConstraintViolationException.class, InvalidInputException.class})
    ProblemDetail handleBadRequest(RuntimeException ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Validation Failed",
                ex.getMessage(),
                "VALIDATION_ERROR",
                request);
    }

    // Any other IllegalArgumentException comes from a library or a bug: never echo its text.
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest request) {
        log.warn(
                "Rejected request {} {} with an unexpected IllegalArgumentException",
                request.getMethod(),
                request.getRequestURI(),
                ex);
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Validation Failed",
                "The request contains an invalid value.",
                "VALIDATION_ERROR",
                request);
    }

    // The default message names Java types ("Failed to convert ... java.util.UUID"); name only the parameter.
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Validation Failed",
                "Parameter '" + ex.getName() + "' has an invalid value.",
                "VALIDATION_ERROR",
                request);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ProblemDetail handleMissingParameter(MissingServletRequestParameterException ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "missing-parameter",
                "Missing Request Parameter",
                "Required parameter '" + ex.getParameterName() + "' is missing.",
                "MISSING_PARAMETER",
                request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ProblemDetail handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.NOT_FOUND, "not-found", "Not Found", "No endpoint matches this path.", "NOT_FOUND", request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ProblemDetail> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        ProblemDetail detail = buildProblem(
                HttpStatus.METHOD_NOT_ALLOWED,
                "method-not-allowed",
                "Method Not Allowed",
                "Method " + ex.getMethod() + " is not supported for this path.",
                "METHOD_NOT_ALLOWED",
                request);
        HttpHeaders headers = new HttpHeaders();
        if (ex.getSupportedHttpMethods() != null) {
            headers.setAllow(ex.getSupportedHttpMethods());
        }
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(headers)
                .body(detail);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ProblemDetail handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        return buildProblem(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "unsupported-media-type",
                "Unsupported Media Type",
                "Content type is not supported; send application/json.",
                "UNSUPPORTED_MEDIA_TYPE",
                request);
    }

    // SSE: the response is already a committed text/event-stream, so no ProblemDetail can be written.
    // A timed-out or abandoned stream is normal; the client reconnects.
    @ExceptionHandler({AsyncRequestTimeoutException.class, AsyncRequestNotUsableException.class})
    void handleAsyncStreamEnded(Exception ex, HttpServletRequest request) {
        log.debug(
                "Async request ended for {}: {}",
                request.getRequestURI(),
                ex.getClass().getSimpleName());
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

    // Postgres unreachable or the pool exhausted (connection-timeout): nothing was written, try again shortly.
    @ExceptionHandler({
        CannotCreateTransactionException.class,
        DataAccessResourceFailureException.class,
        TransientDataAccessResourceException.class
    })
    ResponseEntity<ProblemDetail> handleDatabaseUnavailable(Exception ex, HttpServletRequest request) {
        log.error("Database unavailable for {} {}: {}", request.getMethod(), request.getRequestURI(), ex.toString());
        return serviceUnavailable(
                "service-unavailable",
                "The service is temporarily unavailable. Please try again shortly.",
                "SERVICE_UNAVAILABLE",
                DATABASE_RETRY_AFTER_SECONDS,
                request);
    }

    // The connection died mid-transaction: the statement failed and then the rollback failed too, and Spring
    // reports the rollback failure (masking the original error). Nothing was committed, so it is the same
    // "database unavailable" case and safe to retry; anything else stays a 500. (Found by ChaosIntegrationTest.)
    // If the commit itself broke, nobody knows whether it happened. The same Idempotency-Key finds out.
    @ExceptionHandler(TransactionSystemException.class)
    ResponseEntity<ProblemDetail> handleTransactionSystem(TransactionSystemException ex, HttpServletRequest request) {
        if (isConnectionFailure(ex)) {
            return handleDatabaseUnavailable(ex, request);
        }
        return ResponseEntity.internalServerError().body(handleUnexpected(ex, request));
    }

    /**
     * SQLState class 08 (connection exception), 57P01 to 57P03 (the server is shutting down or starting) or a
     * socket-level I/O error anywhere in the cause chain.
     */
    static boolean isConnectionFailure(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof SQLException sql
                    && sql.getSQLState() != null
                    && (sql.getSQLState().startsWith("08") || sql.getSQLState().startsWith("57P0"))) {
                return true;
            }
            // The connection pool's words for a connection that broke before the rollback. It has no state.
            if (t instanceof SQLException && "Connection is closed".equals(t.getMessage())) {
                return true;
            }
            if (t instanceof SocketException || t instanceof SocketTimeoutException) {
                return true;
            }
        }
        if (ex instanceof TransactionSystemException tse && tse.getApplicationException() != null) {
            return isConnectionFailure(tse.getApplicationException());
        }
        return false;
    }

    // lock_timeout, statement_timeout or a deadlock victim: the transaction rolled back as a whole, so retrying
    // (a money POST with the same Idempotency-Key) is safe.
    @ExceptionHandler({
        PessimisticLockingFailureException.class,
        QueryTimeoutException.class,
        TransientDataAccessException.class
    })
    ResponseEntity<ProblemDetail> handleDatabaseBusy(Exception ex, HttpServletRequest request) {
        log.warn("Database busy for {} {}: {}", request.getMethod(), request.getRequestURI(), ex.toString());
        return serviceUnavailable(
                "database-busy",
                "The system is busy. Nothing was changed; please try again.",
                "DATABASE_BUSY",
                BUSY_RETRY_AFTER_SECONDS,
                request);
    }

    // Spring does not translate every PostgreSQL state: lock_not_available (55P03, from lock_timeout) arrives as
    // UncategorizedSQLException. Treat the transient states as DATABASE_BUSY, anything else as unexpected.
    @ExceptionHandler(UncategorizedSQLException.class)
    ResponseEntity<ProblemDetail> handleUncategorizedSql(UncategorizedSQLException ex, HttpServletRequest request) {
        String sqlState = ex.getSQLException() != null ? ex.getSQLException().getSQLState() : null;
        if (sqlState != null && TRANSIENT_SQL_STATES.contains(sqlState)) {
            return handleDatabaseBusy(ex, request);
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(handleUnexpected(ex, request));
    }

    // A unique / foreign-key race the use case did not translate into a domain error.
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Data integrity violation for {} {}", request.getMethod(), request.getRequestURI(), ex);
        return buildProblem(
                HttpStatus.CONFLICT,
                "conflict",
                "Conflict",
                "The request conflicts with the current state of the data. Refresh and try again.",
                "CONFLICT",
                request);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
        // requestId is in the MDC, so this line can be found from the id the client shows.
        // Never log request bodies: they can contain passwords, tokens or card data.
        log.error("Unhandled exception for {} {}", request.getMethod(), request.getRequestURI(), ex);
        return buildProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "internal-error",
                "Internal Server Error",
                "An unexpected error occurred.",
                "INTERNAL_ERROR",
                request);
    }

    private ResponseEntity<ProblemDetail> serviceUnavailable(
            String slug, String detailMessage, String code, long retryAfterSeconds, HttpServletRequest request) {
        ProblemDetail detail =
                buildProblem(HttpStatus.SERVICE_UNAVAILABLE, slug, "Service Unavailable", detailMessage, code, request);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds))
                .body(detail);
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
        // Set by Micrometer Tracing for the server span; links the error to its distributed trace.
        String traceId = MDC.get("traceId");
        if (traceId != null && !traceId.isBlank()) {
            detail.setProperty("traceId", traceId);
        }
        return detail;
    }
}
