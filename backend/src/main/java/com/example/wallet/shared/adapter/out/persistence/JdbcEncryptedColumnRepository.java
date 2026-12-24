package com.example.wallet.shared.adapter.out.persistence;

import com.example.wallet.shared.application.port.out.EncryptedColumnRepository;
import com.example.wallet.shared.application.port.out.EncryptedColumns.EncryptedColumn;
import com.example.wallet.shared.application.port.out.KeyRotation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Table and column names are constants of the modules, never input. */
@Repository
@SuppressWarnings("java:S2077")
public class JdbcEncryptedColumnRepository implements EncryptedColumnRepository {

    private record Row(UUID id, String value) {}

    private final JdbcClient jdbcClient;

    public JdbcEncryptedColumnRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    @Transactional
    public Optional<UUID> reencryptAfter(UUID after, EncryptedColumn column, KeyRotation cipher, int limit) {
        List<Row> rows = jdbcClient
                .sql("SELECT " + column.id() + " AS id, " + column.column() + " AS value FROM " + column.table()
                        + " WHERE " + column.id() + " > :after AND " + isOld(column)
                        + " ORDER BY " + column.id() + " LIMIT :limit FOR NO KEY UPDATE SKIP LOCKED")
                .param("after", after)
                .param("prefix", cipher.currentPrefix() + "%")
                .param("limit", limit)
                .query(Row.class)
                .list();
        String update =
                "UPDATE " + column.table() + " SET " + column.column() + " = :value WHERE " + column.id() + " = :id";
        for (Row row : rows) {
            jdbcClient
                    .sql(update)
                    .param("value", cipher.reencrypt(row.value()))
                    .param("id", row.id())
                    .update();
        }
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.getLast().id());
    }

    @Override
    public long countOld(EncryptedColumn column, KeyRotation cipher) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM " + column.table() + " WHERE " + isOld(column))
                .param("prefix", cipher.currentPrefix() + "%")
                .query(Long.class)
                .single();
    }

    /** NULL is neither old nor new: NOT LIKE leaves it out. */
    private static String isOld(EncryptedColumn column) {
        return column.column() + " NOT LIKE :prefix";
    }
}
