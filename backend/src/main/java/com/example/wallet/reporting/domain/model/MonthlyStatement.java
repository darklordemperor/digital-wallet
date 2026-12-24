package com.example.wallet.reporting.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.UUID;

/** A generated monthly statement (PDF kept private; served only to the wallet owner). */
public record MonthlyStatement(
        UUID id,
        UUID walletId,
        UUID userId,
        YearMonth month,
        BigDecimal totalIn,
        BigDecimal totalOut,
        long entryCount,
        byte[] pdf,
        Long jobExecutionId,
        Instant createdAt) {

    // Records compare arrays by reference; deepEquals compares the bytes.
    @Override
    public boolean equals(Object other) {
        return other instanceof MonthlyStatement that && Arrays.deepEquals(components(), that.components());
    }

    @Override
    public int hashCode() {
        return Arrays.deepHashCode(components());
    }

    /** Leaves out the totals and the PDF content, which are private to the wallet owner. */
    @Override
    public String toString() {
        return "MonthlyStatement[id=" + id + ", walletId=" + walletId + ", month=" + month + ", entryCount="
                + entryCount + ", pdfBytes=" + (pdf == null ? 0 : pdf.length) + "]";
    }

    private Object[] components() {
        return new Object[] {id, walletId, userId, month, totalIn, totalOut, entryCount, pdf, jobExecutionId, createdAt
        };
    }
}
