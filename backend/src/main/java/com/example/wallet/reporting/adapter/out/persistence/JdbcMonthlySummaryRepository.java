package com.example.wallet.reporting.adapter.out.persistence;

import com.example.wallet.reporting.application.port.out.MonthlySummaryRepository;
import com.example.wallet.reporting.domain.model.MonthlySummary;
import com.example.wallet.shared.domain.model.BangkokMonth;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcMonthlySummaryRepository implements MonthlySummaryRepository {

    private final JdbcClient jdbcClient;

    public JdbcMonthlySummaryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public MonthlySummary summarize(UUID walletId, BangkokMonth month, Instant computedAt) {
        return jdbcClient
                .sql("""
                        SELECT COALESCE(SUM(amount) FILTER (WHERE direction = 'CREDIT'), 0) AS total_in,
                               COALESCE(SUM(amount) FILTER (WHERE direction = 'DEBIT'), 0)  AS total_out,
                               COALESCE(SUM(amount) FILTER (WHERE entry_type = 'TOPUP'), 0) AS topups,
                               COUNT(*) AS entry_count
                        FROM ledger_entries
                        WHERE wallet_id = :walletId AND created_at >= :start AND created_at < :end
                        """)
                .param("walletId", walletId)
                .param("start", OffsetDateTime.ofInstant(month.start(), ZoneOffset.UTC))
                .param("end", OffsetDateTime.ofInstant(month.endExclusive(), ZoneOffset.UTC))
                .query((rs, rowNum) -> new MonthlySummary(
                        walletId,
                        month.month(),
                        rs.getBigDecimal("total_in"),
                        rs.getBigDecimal("total_out"),
                        rs.getBigDecimal("topups"),
                        rs.getLong("entry_count"),
                        computedAt))
                .single();
    }
}
