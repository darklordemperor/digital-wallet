package com.example.wallet.config.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.SocketException;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.TransactionSystemException;

/** What the caller may simply try again (503), and what is an error of ours (500). */
class ConnectionFailureTest {

    @ParameterizedTest
    @CsvSource({"08006,true", "57P01,true", "57P03,true", "57014,false", "23505,false"})
    void theReasonBehindAFailedRollbackShouldDecide(String sqlState, boolean unavailable) {
        // PostgreSQL is stopped during a transfer: the rollback fails as well.
        TransactionSystemException ex = new TransactionSystemException("rollback failed", new SQLException("other"));
        ex.initApplicationException(
                new DataAccessResourceFailureException("statement failed", new SQLException("reason", sqlState)));

        assertThat(GlobalExceptionHandler.isConnectionFailure(ex)).isEqualTo(unavailable);
    }

    /** Then Spring does not keep the first error. */
    @Test
    void aFailedRollbackAfterAFailedCommitShouldCount() {
        assertThat(GlobalExceptionHandler.isConnectionFailure(new TransactionSystemException(
                        "JDBC rollback failed", new SQLException("Connection is closed"))))
                .isTrue();
    }

    @Test
    void aBrokenConnectionShouldCountWithoutASqlState() {
        assertThat(GlobalExceptionHandler.isConnectionFailure(
                        new IllegalStateException(new SocketException("Connection reset"))))
                .isTrue();
        assertThat(GlobalExceptionHandler.isConnectionFailure(new IllegalStateException("other")))
                .isFalse();
    }
}
