package com.example.wallet.reporting.adapter.out.persistence;

import com.example.wallet.reporting.application.port.out.DailySummaryRepository;
import com.example.wallet.reporting.domain.model.DailySummaryPoint;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcDailySummaryRepository implements DailySummaryRepository {

    private final JdbcClient jdbcClient;

    public JdbcDailySummaryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void recordTransferOut(UUID walletId, LocalDate date, BigDecimal amount) {
        jdbcClient
                .sql("""
                        INSERT INTO reporting.daily_wallet_summaries
                            (wallet_id, summary_date, total_out, transfer_count)
                        VALUES (:walletId, :summaryDate, :amount, 1)
                        ON CONFLICT (wallet_id, summary_date)
                        DO UPDATE SET
                            total_out = daily_wallet_summaries.total_out + EXCLUDED.total_out,
                            transfer_count = daily_wallet_summaries.transfer_count + 1,
                            updated_at = NOW()
                        """)
                .param("walletId", walletId)
                .param("summaryDate", date)
                .param("amount", amount)
                .update();
    }

    @Override
    public void recordTransferIn(UUID walletId, LocalDate date, BigDecimal amount) {
        jdbcClient
                .sql("""
                        INSERT INTO reporting.daily_wallet_summaries (wallet_id, summary_date, total_in, transfer_count)
                        VALUES (:walletId, :summaryDate, :amount, 1)
                        ON CONFLICT (wallet_id, summary_date)
                        DO UPDATE SET
                            total_in = daily_wallet_summaries.total_in + EXCLUDED.total_in,
                            transfer_count = daily_wallet_summaries.transfer_count + 1,
                            updated_at = NOW()
                        """)
                .param("walletId", walletId)
                .param("summaryDate", date)
                .param("amount", amount)
                .update();
    }

    @Override
    public void subtractTransferOut(UUID walletId, LocalDate date, BigDecimal amount) {
        jdbcClient
                .sql("""
                        UPDATE reporting.daily_wallet_summaries
                        SET total_out = GREATEST(0, total_out - :amount),
                            updated_at = NOW()
                        WHERE wallet_id = :walletId AND summary_date = :summaryDate
                        """)
                .param("walletId", walletId)
                .param("summaryDate", date)
                .param("amount", amount)
                .update();
    }

    @Override
    public void subtractTransferIn(UUID walletId, LocalDate date, BigDecimal amount) {
        jdbcClient
                .sql("""
                        UPDATE reporting.daily_wallet_summaries
                        SET total_in = GREATEST(0, total_in - :amount),
                            updated_at = NOW()
                        WHERE wallet_id = :walletId AND summary_date = :summaryDate
                        """)
                .param("walletId", walletId)
                .param("summaryDate", date)
                .param("amount", amount)
                .update();
    }

    @Override
    public List<DailySummaryPoint> findByWalletIdAndDateRange(UUID walletId, LocalDate fromDate, LocalDate toDate) {
        return jdbcClient
                .sql("""
                        SELECT summary_date, total_in, total_out, transfer_count
                        FROM reporting.daily_wallet_summaries
                        WHERE wallet_id = :walletId
                          AND summary_date >= :fromDate
                          AND summary_date <= :toDate
                        ORDER BY summary_date ASC
                        """)
                .param("walletId", walletId)
                .param("fromDate", fromDate)
                .param("toDate", toDate)
                .query(this::mapSummary)
                .list();
    }

    private DailySummaryPoint mapSummary(ResultSet rs, int rowNum) throws SQLException {
        return new DailySummaryPoint(
                rs.getObject("summary_date", LocalDate.class),
                rs.getBigDecimal("total_in"),
                rs.getBigDecimal("total_out"),
                rs.getInt("transfer_count"));
    }
}
