package com.example.wallet.reporting.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Holds a byte[], so it must compare the content, not the reference. */
class MonthlyStatementTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");

    private static MonthlyStatement statement(String totalIn, byte[] pdf) {
        return new MonthlyStatement(
                ID, ID, ID, YearMonth.of(2026, 11), new BigDecimal(totalIn), new BigDecimal("4.56"), 3, pdf, 9L, AT);
    }

    @Test
    void statementsComparePdfContent() {
        MonthlyStatement statement = statement("123.45", new byte[] {1, 2});

        assertThat(statement)
                .isEqualTo(statement("123.45", new byte[] {1, 2}))
                .hasSameHashCodeAs(statement("123.45", new byte[] {1, 2}))
                .isNotEqualTo(statement("123.45", new byte[] {1, 3}))
                .isNotEqualTo(statement("123.46", new byte[] {1, 2}))
                .isNotEqualTo("statement");
        assertThat(statement.hashCode())
                .isNotEqualTo(statement("123.45", new byte[] {1, 3}).hashCode());
    }

    @Test
    void statementTextLeavesOutAmounts() {
        assertThat(statement("123.45", new byte[] {1, 2}))
                .asString()
                .contains("pdfBytes=2", "month=2026-11")
                .doesNotContain("123.45", "4.56");
        assertThat(statement("123.45", null)).asString().contains("pdfBytes=0");
    }
}
