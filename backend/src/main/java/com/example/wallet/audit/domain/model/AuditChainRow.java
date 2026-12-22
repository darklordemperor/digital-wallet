package com.example.wallet.audit.domain.model;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.UUID;

/**
 * One audit row as the hash chain sees it. {@link #canonical(long)} is the exact byte input that is hashed,
 * so it must never change for sealed rows (a new format would need a new chain version).
 */
public record AuditChainRow(
        UUID id,
        Long chainSeq,
        UUID actorUserId,
        String action,
        String entityType,
        UUID entityId,
        String requestId,
        String metadataJson,
        Instant createdAt,
        byte[] prevHash,
        byte[] rowHash) {

    /** Length-prefixed fields, so no value can be shifted into its neighbour to forge the same input. */
    public byte[] canonical(long seq) {
        StringBuilder out = new StringBuilder("v1");
        append(out, Long.toString(seq));
        append(out, id.toString());
        append(out, actorUserId == null ? "" : actorUserId.toString());
        append(out, action);
        append(out, entityType);
        append(out, entityId.toString());
        append(out, requestId == null ? "" : requestId);
        append(out, metadataJson);
        // Postgres keeps microseconds; truncating makes the input identical however the instant was read.
        append(out, createdAt.truncatedTo(ChronoUnit.MICROS).toString());
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    // Records compare arrays by reference; deepEquals compares the bytes.
    @Override
    public boolean equals(Object other) {
        return other instanceof AuditChainRow that && Arrays.deepEquals(components(), that.components());
    }

    @Override
    public int hashCode() {
        return Arrays.deepHashCode(components());
    }

    /** Identifies the row and its hashes; leaves out metadata, which may hold personal data. */
    @Override
    public String toString() {
        return "AuditChainRow[id=" + id + ", chainSeq=" + chainSeq + ", action=" + action + ", prevHash="
                + hex(prevHash) + ", rowHash=" + hex(rowHash) + "]";
    }

    private static String hex(byte[] hash) {
        return hash == null ? "null" : HexFormat.of().formatHex(hash);
    }

    private Object[] components() {
        return new Object[] {
            id,
            chainSeq,
            actorUserId,
            action,
            entityType,
            entityId,
            requestId,
            metadataJson,
            createdAt,
            prevHash,
            rowHash
        };
    }

    private static void append(StringBuilder out, String value) {
        out.append('|').append(value.length()).append(':').append(value);
    }
}
