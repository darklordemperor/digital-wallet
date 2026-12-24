package com.example.wallet.reporting.adapter.out.persistence;

import com.example.wallet.reporting.application.port.out.MonthlyStatementRepository;
import com.example.wallet.reporting.domain.model.MonthlyStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcMonthlyStatementRepository implements MonthlyStatementRepository {

    private final JdbcClient jdbcClient;

    public JdbcMonthlyStatementRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public boolean exists(UUID walletId, YearMonth month) {
        return jdbcClient
                .sql("SELECT EXISTS (SELECT 1 FROM reporting.monthly_statements WHERE wallet_id = :w"
                        + " AND statement_month = :m)")
                .param("w", walletId)
                .param("m", month.atDay(1))
                .query(Boolean.class)
                .single();
    }

    @Override
    public boolean insertIfAbsent(MonthlyStatement s) {
        return jdbcClient
                        .sql("""
                                INSERT INTO reporting.monthly_statements
                                    (wallet_id, user_id, statement_month, total_in, total_out, entry_count, pdf,
                                     job_execution_id)
                                VALUES (:w, :u, :m, :in, :out, :count, :pdf, :job)
                                ON CONFLICT (wallet_id, statement_month) DO NOTHING
                                """)
                        .param("w", s.walletId())
                        .param("u", s.userId())
                        .param("m", s.month().atDay(1))
                        .param("in", s.totalIn())
                        .param("out", s.totalOut())
                        .param("count", s.entryCount())
                        .param("pdf", s.pdf())
                        .param("job", s.jobExecutionId())
                        .update()
                == 1;
    }

    @Override
    public Optional<MonthlyStatement> findByUserAndMonth(UUID userId, YearMonth month) {
        return jdbcClient
                .sql("SELECT * FROM reporting.monthly_statements WHERE user_id = :u AND statement_month = :m")
                .param("u", userId)
                .param("m", month.atDay(1))
                .query((rs, n) -> map(rs, rs.getBytes("pdf")))
                .optional();
    }

    @Override
    public List<MonthlyStatement> listByUser(UUID userId) {
        return jdbcClient
                .sql("""
                        SELECT id, wallet_id, user_id, statement_month, total_in, total_out, entry_count,
                               job_execution_id, created_at
                        FROM reporting.monthly_statements WHERE user_id = :u ORDER BY statement_month DESC
                        """)
                .param("u", userId)
                .query((rs, n) -> map(rs, null))
                .list();
    }

    private static MonthlyStatement map(ResultSet rs, byte[] pdf) throws SQLException {
        long job = rs.getLong("job_execution_id");
        return new MonthlyStatement(
                rs.getObject("id", UUID.class),
                rs.getObject("wallet_id", UUID.class),
                rs.getObject("user_id", UUID.class),
                YearMonth.from(rs.getObject("statement_month", LocalDate.class)),
                rs.getBigDecimal("total_in"),
                rs.getBigDecimal("total_out"),
                rs.getLong("entry_count"),
                pdf,
                rs.wasNull() ? null : job,
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
