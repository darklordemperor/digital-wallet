package com.example.wallet.audit.adapter.out.persistence;

import com.example.wallet.audit.application.port.out.AuditChainRepository;
import com.example.wallet.audit.domain.model.AuditChainRow;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAuditChainRepository implements AuditChainRepository {

    /** Arbitrary constant key for pg_try_advisory_xact_lock (one sealer across all backend instances). */
    private static final long SEALER_LOCK_KEY = 0x41554449543031L;

    static final String COLUMNS = """
            SELECT id, chain_seq, actor_user_id, action, entity_type, entity_id, request_id,
                   metadata::text AS metadata, created_at, prev_hash, row_hash
            """;
    private static final String SELECT = COLUMNS + " FROM audit.audit_logs";

    private final JdbcClient jdbcClient;

    public JdbcAuditChainRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public boolean tryLockSealer() {
        return Boolean.TRUE.equals(jdbcClient
                .sql("SELECT pg_try_advisory_xact_lock(:key)")
                .param("key", SEALER_LOCK_KEY)
                .query(Boolean.class)
                .single());
    }

    @Override
    public Optional<AuditChainRow> findHead() {
        return jdbcClient
                .sql(SELECT + " WHERE chain_seq IS NOT NULL ORDER BY chain_seq DESC LIMIT 1")
                .query(JdbcAuditChainRepository::map)
                .optional();
    }

    @Override
    public List<AuditChainRow> findUnsealed(int limit) {
        return jdbcClient
                .sql(SELECT + " WHERE chain_seq IS NULL ORDER BY created_at, id LIMIT :limit")
                .param("limit", limit)
                .query(JdbcAuditChainRepository::map)
                .list();
    }

    @Override
    public void seal(AuditChainRow row, long chainSeq, byte[] prevHash, byte[] rowHash) {
        int updated = jdbcClient
                .sql("""
                        UPDATE audit.audit_logs SET chain_seq = :seq, prev_hash = :prev, row_hash = :hash
                        WHERE id = :id AND created_at = :createdAt AND chain_seq IS NULL
                        """)
                .param("seq", chainSeq)
                .param("prev", prevHash)
                .param("hash", rowHash)
                .param("id", row.id())
                // Leads to the one partition that has the row.
                .param("createdAt", OffsetDateTime.ofInstant(row.createdAt(), ZoneOffset.UTC))
                .update();
        if (updated != 1) {
            throw new IllegalStateException("Audit row " + row.id() + " was sealed concurrently");
        }
    }

    @Override
    public List<AuditChainRow> findSealedAfter(long afterSeq, int limit) {
        return jdbcClient
                .sql(SELECT + " WHERE chain_seq > :after ORDER BY chain_seq LIMIT :limit")
                .param("after", afterSeq)
                .param("limit", limit)
                .query(JdbcAuditChainRepository::map)
                .list();
    }

    @Override
    public long countSealed() {
        return jdbcClient
                .sql("SELECT count(*) FROM audit.audit_logs WHERE chain_seq IS NOT NULL")
                .query(Long.class)
                .single();
    }

    @Override
    public long countUnsealed() {
        return jdbcClient
                .sql("SELECT count(*) FROM audit.audit_logs WHERE chain_seq IS NULL")
                .query(Long.class)
                .single();
    }

    static AuditChainRow map(ResultSet rs, int rowNum) throws SQLException {
        return new AuditChainRow(
                rs.getObject("id", UUID.class),
                rs.getObject("chain_seq", Long.class),
                rs.getObject("actor_user_id", UUID.class),
                rs.getString("action"),
                rs.getString("entity_type"),
                rs.getObject("entity_id", UUID.class),
                rs.getString("request_id"),
                rs.getString("metadata"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getBytes("prev_hash"),
                rs.getBytes("row_hash"));
    }
}
