package com.example.wallet.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import java.time.Clock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.MissingServletRequestParameterException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler(Clock.systemUTC());
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/transfers");
    private final Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void attachAppender() {
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        logger.detachAppender(appender);
    }

    @Test
    void unexpectedExceptionShouldBeLoggedWithStackTraceButAnsweredGenerically() {
        ProblemDetail detail = handler.handleUnexpected(new IllegalStateException("db password=secret"), request);

        assertThat(detail.getStatus()).isEqualTo(500);
        assertThat(detail.getDetail()).isEqualTo("An unexpected error occurred.");
        assertThat(detail.getProperties()).containsEntry("code", "INTERNAL_ERROR");
        assertThat(appender.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getFormattedMessage()).contains("POST /api/v1/transfers");
            assertThat(event.getThrowableProxy()).isNotNull();
        });
    }

    @Test
    void explicitValidationMessageShouldReachTheClient() {
        ProblemDetail detail =
                handler.handleBadRequest(new InvalidInputException("Month must be formatted as YYYY-MM."), request);

        assertThat(detail.getStatus()).isEqualTo(400);
        assertThat(detail.getDetail()).isEqualTo("Month must be formatted as YYYY-MM.");
    }

    @Test
    void otherIllegalArgumentTextShouldNotLeak() {
        ProblemDetail detail = handler.handleIllegalArgument(
                new IllegalArgumentException("Invalid UUID string: com.example.internal"), request);

        assertThat(detail.getStatus()).isEqualTo(400);
        assertThat(detail.getDetail()).isEqualTo("The request contains an invalid value.");
        assertThat(appender.list)
                .singleElement()
                .extracting(ILoggingEvent::getLevel)
                .isEqualTo(Level.WARN);
    }

    @Test
    void databaseOutageShouldBe503WithRetryAfter() {
        var response = handler.handleDatabaseUnavailable(
                new org.springframework.transaction.CannotCreateTransactionException("Connection refused"), request);

        assertThat(response.getStatusCode().value()).isEqualTo(503);
        assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("5");
        assertThat(response.getBody().getProperties()).containsEntry("code", "SERVICE_UNAVAILABLE");
        assertThat(response.getBody().getDetail()).doesNotContain("Connection refused");
    }

    @Test
    void lockAndStatementTimeoutsShouldBeRetryable503() {
        for (RuntimeException ex : java.util.List.<RuntimeException>of(
                new org.springframework.dao.CannotAcquireLockException("lock timeout"),
                new org.springframework.dao.QueryTimeoutException("statement timeout"))) {
            var response = handler.handleDatabaseBusy(ex, request);

            assertThat(response.getStatusCode().value()).isEqualTo(503);
            assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("1");
            assertThat(response.getBody().getProperties()).containsEntry("code", "DATABASE_BUSY");
        }
    }

    @Test
    void uncategorizedLockTimeoutShouldBeBusyButOtherStatesUnexpected() {
        var lockTimeout = new org.springframework.jdbc.UncategorizedSQLException(
                "select", "SELECT 1", new java.sql.SQLException("canceling statement due to lock timeout", "55P03"));
        assertThat(handler.handleUncategorizedSql(lockTimeout, request)
                        .getBody()
                        .getProperties())
                .containsEntry("code", "DATABASE_BUSY");

        var other = new org.springframework.jdbc.UncategorizedSQLException(
                "select", "SELECT 1", new java.sql.SQLException("something odd", "XX000"));
        var response = handler.handleUncategorizedSql(other, request);
        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody().getProperties()).containsEntry("code", "INTERNAL_ERROR");
    }

    @Test
    void untranslatedIntegrityViolationShouldBe409WithoutSqlDetails() {
        ProblemDetail detail = handler.handleDataIntegrity(
                new org.springframework.dao.DuplicateKeyException(
                        "duplicate key value violates \"users_email_unique\""),
                request);

        assertThat(detail.getStatus()).isEqualTo(409);
        assertThat(detail.getProperties()).containsEntry("code", "CONFLICT");
        assertThat(detail.getDetail()).doesNotContain("users_email_unique");
    }

    @Test
    void missingParameterShouldBe400WithItsName() {
        ProblemDetail detail =
                handler.handleMissingParameter(new MissingServletRequestParameterException("month", "String"), request);

        assertThat(detail.getStatus()).isEqualTo(400);
        assertThat(detail.getDetail()).contains("'month'");
        assertThat(detail.getProperties()).containsEntry("code", "MISSING_PARAMETER");
    }
}
