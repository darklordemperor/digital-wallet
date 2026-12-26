package com.example.wallet.audit.application.usecase;

import com.example.wallet.audit.domain.model.AuditChainRow;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.DigestInputStream;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import tools.jackson.databind.json.JsonMapper;

/**
 * The file of a month: one JSON object per line, compressed with gzip. Plain enough to be read in ten years without
 * this application. Never holds more than one row in memory.
 */
final class AuditArchiveFile {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** The metadata is text and not JSON, because the hash was made over exactly this text. */
    private record Line(
            long seq,
            UUID id,
            UUID actorUserId,
            String action,
            String entityType,
            UUID entityId,
            String requestId,
            String metadata,
            String createdAt,
            String prevHash,
            String hash) {}

    private AuditArchiveFile() {}

    static final class Writer implements AutoCloseable {

        private final DigestOutputStream digest;
        private final GZIPOutputStream gzip;

        Writer(OutputStream out) throws IOException {
            digest = new DigestOutputStream(out, sha256());
            gzip = new GZIPOutputStream(digest);
        }

        void write(AuditChainRow row) throws IOException {
            gzip.write(JSON.writeValueAsBytes(new Line(
                    row.chainSeq(),
                    row.id(),
                    row.actorUserId(),
                    row.action(),
                    row.entityType(),
                    row.entityId(),
                    row.requestId(),
                    row.metadataJson(),
                    row.createdAt().toString(),
                    hex(row.prevHash()),
                    hex(row.rowHash()))));
            gzip.write('\n');
        }

        /** Of the compressed file. Call it after {@link #close()}. */
        String sha256Hex() {
            return HexFormat.of().formatHex(digest.getMessageDigest().digest());
        }

        @Override
        public void close() throws IOException {
            gzip.close();
        }
    }

    /** Passes every row on and returns the SHA-256 of the compressed file. */
    static String read(InputStream file, Consumer<AuditChainRow> rows) throws IOException {
        DigestInputStream digest = new DigestInputStream(file, sha256());
        try (BufferedReader lines =
                new BufferedReader(new InputStreamReader(new GZIPInputStream(digest), StandardCharsets.UTF_8))) {
            String text;
            while ((text = lines.readLine()) != null) {
                Line line = JSON.readValue(text, Line.class);
                rows.accept(new AuditChainRow(
                        line.id(),
                        line.seq(),
                        line.actorUserId(),
                        line.action(),
                        line.entityType(),
                        line.entityId(),
                        line.requestId(),
                        line.metadata(),
                        Instant.parse(line.createdAt()),
                        bytes(line.prevHash()),
                        bytes(line.hash())));
            }
            // gzip stops at its own end; anything after it must count for the digest too.
            digest.transferTo(OutputStream.nullOutputStream());
            return HexFormat.of().formatHex(digest.getMessageDigest().digest());
        }
    }

    private static String hex(byte[] value) {
        return value == null ? null : HexFormat.of().formatHex(value);
    }

    private static byte[] bytes(String hex) {
        return hex == null ? null : HexFormat.of().parseHex(hex);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
