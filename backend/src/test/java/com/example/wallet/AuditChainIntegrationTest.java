package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.wallet.audit.api.AuditChainVerification;
import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.audit.application.usecase.AuditChainUseCase;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AuditChainIntegrationTest {

    @Autowired
    private AuditChainUseCase auditChainUseCase;

    @Autowired
    private AuditTrail auditTrail;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void sealedChainShouldVerifyAndDetectEditsAndDeletions() {
        UUID entityId = UUID.randomUUID();
        for (int i = 0; i < 3; i++) {
            auditTrail.record(new AuditLog(null, "CHAIN_TEST", "TEST", entityId, "req-" + i, "{\"step\":" + i + "}"));
        }
        auditChainUseCase.sealPending(Integer.MAX_VALUE);

        AuditChainVerification clean = auditChainUseCase.verify();
        assertThat(clean.intact()).isTrue();
        assertThat(clean.sealedRows()).isGreaterThanOrEqualTo(3);
        assertThat(clean.unsealedRows()).isZero();

        long victimSeq = jdbcClient
                .sql("SELECT chain_seq FROM audit.audit_logs WHERE entity_id = :id AND request_id = 'req-1'")
                .param("id", entityId)
                .query(Long.class)
                .single();

        // The trigger stops the application role from editing or deleting sealed rows.
        assertThatThrownBy(() -> jdbcClient
                        .sql("UPDATE audit.audit_logs SET metadata = '{\"step\":99}' WHERE chain_seq = :seq")
                        .param("seq", victimSeq)
                        .update())
                .isInstanceOf(DataAccessException.class)
                .rootCause()
                .hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbcClient
                        .sql("DELETE FROM audit.audit_logs WHERE chain_seq = :seq")
                        .param("seq", victimSeq)
                        .update())
                .isInstanceOf(DataAccessException.class)
                .rootCause()
                .hasMessageContaining("cannot be deleted");

        // Someone with enough privileges to bypass the trigger is still caught by the chain.
        withGuardDisabled(() -> {
            jdbcClient
                    .sql("UPDATE audit.audit_logs SET metadata = '{\"step\":99}' WHERE chain_seq = :seq")
                    .param("seq", victimSeq)
                    .update();
            try {
                AuditChainVerification edited = auditChainUseCase.verify();
                assertThat(edited.intact()).isFalse();
                assertThat(edited.brokenAtSeq()).isEqualTo(victimSeq);
                assertThat(edited.reason()).isEqualTo("HASH_MISMATCH");
            } finally {
                jdbcClient
                        .sql("UPDATE audit.audit_logs SET metadata = '{\"step\":1}' WHERE chain_seq = :seq")
                        .param("seq", victimSeq)
                        .update();
            }

            jdbcClient
                    .sql("CREATE TABLE audit_chain_test_backup AS SELECT * FROM audit.audit_logs"
                            + " WHERE chain_seq = :seq")
                    .param("seq", victimSeq)
                    .update();
            jdbcClient
                    .sql("DELETE FROM audit.audit_logs WHERE chain_seq = :seq")
                    .param("seq", victimSeq)
                    .update();
            try {
                AuditChainVerification deleted = auditChainUseCase.verify();
                assertThat(deleted.brokenAtSeq()).isEqualTo(victimSeq);
                assertThat(deleted.reason()).isEqualTo("SEQUENCE_GAP");
            } finally {
                jdbcClient
                        .sql("INSERT INTO audit.audit_logs SELECT * FROM audit_chain_test_backup")
                        .update();
                jdbcClient.sql("DROP TABLE audit_chain_test_backup").update();
            }
        });

        assertThat(auditChainUseCase.verify().intact()).isTrue();
    }

    @Test
    void newRowsShouldContinueTheExistingChain() {
        auditChainUseCase.sealPending(Integer.MAX_VALUE);
        long headBefore = head();
        auditTrail.record(new AuditLog(null, "CHAIN_TEST", "TEST", UUID.randomUUID(), null, "{}"));

        assertThat(auditChainUseCase.sealPending(Integer.MAX_VALUE)).isEqualTo(1);
        assertThat(head()).isEqualTo(headBefore + 1);
        assertThat(auditChainUseCase.verify().intact()).isTrue();
    }

    private long head() {
        return jdbcClient
                .sql("SELECT COALESCE(MAX(chain_seq), 0) FROM audit.audit_logs")
                .query(Long.class)
                .single();
    }

    /** Simulates an attacker with table-owner privileges (pooled connections, so no session-local state). */
    private void withGuardDisabled(Runnable body) {
        jdbcClient
                .sql("ALTER TABLE audit.audit_logs DISABLE TRIGGER trg_audit_logs_guard")
                .update();
        try {
            body.run();
        } finally {
            jdbcClient
                    .sql("ALTER TABLE audit.audit_logs ENABLE TRIGGER trg_audit_logs_guard")
                    .update();
        }
    }
}
