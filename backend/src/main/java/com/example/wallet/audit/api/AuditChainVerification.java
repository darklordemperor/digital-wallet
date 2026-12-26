package com.example.wallet.audit.api;

import java.time.Instant;

/**
 * Result of walking the audit hash chain.
 *
 * @param sealedRows rows checked; months in object storage are not included
 * @param unsealedRows rows not yet linked (normally only the last few seconds of activity)
 * @param brokenAtSeq first chain position that failed, {@code null} when intact
 * @param reason why it failed ({@code HASH_MISMATCH}, {@code PREV_HASH_MISMATCH}, {@code SEQUENCE_GAP},
 *     {@code DUPLICATE_SEQUENCE}, {@code ARCHIVE_SEAL_MISMATCH})
 */
public record AuditChainVerification(
        long sealedRows, long unsealedRows, Long brokenAtSeq, String reason, Instant checkedAt) {

    public boolean intact() {
        return brokenAtSeq == null;
    }
}
