package com.example.wallet.audit.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Holds a byte[], so it must compare the content, not the reference. */
class AuditChainRowTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");

    private static AuditChainRow row(String metadata, byte[] prevHash, byte[] rowHash) {
        return new AuditChainRow(ID, 7L, ID, "TOPUP", "WALLET", ID, "req-1", metadata, AT, prevHash, rowHash);
    }

    @Test
    void auditRowsCompareHashContent() {
        AuditChainRow row = row("{}", new byte[] {1}, new byte[] {2});

        assertThat(row)
                .isEqualTo(row("{}", new byte[] {1}, new byte[] {2}))
                .hasSameHashCodeAs(row("{}", new byte[] {1}, new byte[] {2}))
                .isNotEqualTo(row("{}", new byte[] {9}, new byte[] {2}))
                .isNotEqualTo(row("{}", new byte[] {1}, new byte[] {9}))
                .isNotEqualTo(row("{\"a\":1}", new byte[] {1}, new byte[] {2}))
                .isNotEqualTo("row");
        assertThat(row.hashCode())
                .isNotEqualTo(row("{}", new byte[] {1}, new byte[] {9}).hashCode());
    }

    @Test
    void auditRowTextShowsHashesButNotMetadata() {
        assertThat(row("private-metadata", null, new byte[] {(byte) 0xab}))
                .asString()
                .contains("prevHash=null", "rowHash=ab", "chainSeq=7")
                .doesNotContain("private-metadata");
    }
}
