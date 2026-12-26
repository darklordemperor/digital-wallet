package com.example.wallet.audit.adapter.out.persistence;

import com.example.wallet.audit.application.port.out.AuditArchiveRepository;
import com.example.wallet.audit.domain.model.ArchivedMonth;
import com.example.wallet.audit.domain.model.AuditChainRow;
import com.example.wallet.audit.domain.model.ChainRange;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Partition names are made from a year and a month, never from input. */
@Repository
@SuppressWarnings("java:S2077")
public class JdbcAuditArchiveRepository implements AuditArchiveRepository {

    private static final DateTimeFormatter SUFFIX = DateTimeFormatter.ofPattern("yyyy_MM");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final String SELECT = """
            SELECT month, object_key, sha256, row_count, size_bytes, ranges::text AS ranges, seal, archived_at
            FROM audit.audit_archives
            """;

    private final JdbcClient jdbcClient;

    public JdbcAuditArchiveRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public List<YearMonth> monthsBefore(YearMonth limit) {
        return jdbcClient.sql("""
                        SELECT right(c.relname, 7)
                        FROM pg_inherits i JOIN pg_class c ON c.oid = i.inhrelid
                        WHERE i.inhparent = 'audit.audit_logs'::regclass
                          AND c.relname ~ '^audit_logs_[0-9]{4}_[0-9]{2}$'
                        ORDER BY 1
                        """).query(String.class).list().stream()
                .map(suffix -> YearMonth.parse(suffix, SUFFIX))
                .filter(month -> month.isBefore(limit))
                .toList();
    }

    @Override
    public long countUnsealed(YearMonth month) {
        return count(month, " WHERE chain_seq IS NULL");
    }

    @Override
    public List<AuditChainRow> findOfMonth(YearMonth month, long afterSeq, int limit) {
        return jdbcClient
                .sql(JdbcAuditChainRepository.COLUMNS + " FROM " + partition(month)
                        + " WHERE chain_seq > :after ORDER BY chain_seq LIMIT :limit")
                .param("after", afterSeq)
                .param("limit", limit)
                .query(JdbcAuditChainRepository::map)
                .list();
    }

    @Override
    @Transactional
    public void replacePartition(ArchivedMonth month, byte[] seal) {
        detach(month.month());
        long present = count(month.month(), "");
        if (present != month.rows()) {
            throw new IllegalStateException(month.month() + " has " + present + " audit rows, its archive "
                    + month.rows() + "; nothing changed");
        }
        jdbcClient
                .sql("""
                        INSERT INTO audit.audit_archives
                            (month, object_key, sha256, row_count, size_bytes, ranges, seal, archived_at)
                        VALUES (:month, :objectKey, :sha256, :rows, :size, CAST(:ranges AS jsonb), :seal, :archivedAt)
                        """)
                .param("month", month.month().atDay(1))
                .param("objectKey", month.objectKey())
                .param("sha256", month.sha256())
                .param("rows", month.rows())
                .param("size", month.sizeBytes())
                .param("ranges", JSON.writeValueAsString(month.ranges()))
                .param("seal", seal)
                .param("archivedAt", OffsetDateTime.ofInstant(month.archivedAt(), ZoneOffset.UTC))
                .update();
        drop(month.month());
    }

    @Override
    @Transactional
    public void dropEmptyPartition(YearMonth month) {
        detach(month);
        if (count(month, "") > 0) {
            throw new IllegalStateException(month + " is not empty any more");
        }
        drop(month);
    }

    /**
     * Needs the table for itself for a moment. If a long query is reading it, waiting would make every new audit row,
     * and with it every transfer, wait behind us. So give up at once and try again with the next run.
     */
    private void detach(YearMonth month) {
        jdbcClient.sql("SET LOCAL lock_timeout = '200ms'").update();
        jdbcClient
                .sql("ALTER TABLE audit.audit_logs DETACH PARTITION " + partition(month))
                .update();
    }

    private void drop(YearMonth month) {
        jdbcClient.sql("DROP TABLE " + partition(month)).update();
    }

    private long count(YearMonth month, String where) {
        return jdbcClient
                .sql("SELECT count(*) FROM " + partition(month) + where)
                .query(Long.class)
                .single();
    }

    @Override
    public List<Sealed> findAll() {
        return jdbcClient
                .sql(SELECT + " ORDER BY month")
                .query(JdbcAuditArchiveRepository::map)
                .list();
    }

    @Override
    public Optional<Sealed> find(YearMonth month) {
        return jdbcClient
                .sql(SELECT + " WHERE month = :month")
                .param("month", month.atDay(1))
                .query(JdbcAuditArchiveRepository::map)
                .optional();
    }

    private static String partition(YearMonth month) {
        return "audit.audit_logs_" + month.format(SUFFIX);
    }

    private static Sealed map(ResultSet rs, int rowNum) throws SQLException {
        ArchivedMonth month = new ArchivedMonth(
                YearMonth.from(rs.getObject("month", LocalDate.class)),
                rs.getString("object_key"),
                rs.getString("sha256"),
                rs.getLong("row_count"),
                rs.getLong("size_bytes"),
                JSON.readValue(rs.getString("ranges"), new TypeReference<List<ChainRange>>() {}),
                rs.getObject("archived_at", OffsetDateTime.class).toInstant());
        return new Sealed(month, rs.getBytes("seal"));
    }
}
