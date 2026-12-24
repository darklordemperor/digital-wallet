package com.example.wallet.shared.adapter.out.persistence;

import com.example.wallet.shared.application.port.out.PartitionRepository;
import java.time.YearMonth;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Table names are constants of the modules, never input. */
@Repository
@SuppressWarnings("java:S2077")
public class JdbcPartitionRepository implements PartitionRepository {

    private final JdbcClient jdbcClient;

    public JdbcPartitionRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    @Transactional
    public int addMonths(String table, YearMonth first, YearMonth last) {
        return jdbcClient
                .sql("SELECT shared.add_month_partitions(CAST(:table AS regclass), :first, :last)")
                .param("table", table)
                .param("first", first.atDay(1))
                .param("last", last.atDay(1))
                .query(Integer.class)
                .single();
    }

    @Override
    public long countUnpartitioned(String table) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM " + table + "_default")
                .query(Long.class)
                .single();
    }
}
