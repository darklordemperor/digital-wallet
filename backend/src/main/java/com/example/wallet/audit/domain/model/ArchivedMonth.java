package com.example.wallet.audit.domain.model;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;

/** A month of the audit log in object storage. */
public record ArchivedMonth(
        YearMonth month,
        String objectKey,
        String sha256,
        long rows,
        long sizeBytes,
        List<ChainRange> ranges,
        Instant archivedAt) {

    /** What the seal covers. The start differs from every audit row's, so no seal can be taken for a row's hash. */
    public byte[] canonical() {
        StringBuilder out = new StringBuilder("archive-v1");
        out.append('|').append(month);
        out.append('|').append(objectKey);
        out.append('|').append(sha256);
        out.append('|').append(rows);
        ranges.forEach(range -> out.append('|')
                .append(range.first())
                .append('-')
                .append(range.last())
                .append(':')
                .append(range.lastHash()));
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }
}
