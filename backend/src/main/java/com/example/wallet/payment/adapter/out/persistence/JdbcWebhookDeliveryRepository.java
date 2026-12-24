package com.example.wallet.payment.adapter.out.persistence;

import com.example.wallet.payment.api.WebhookDelivery;
import com.example.wallet.payment.application.port.out.WebhookDeliveryRepository;
import com.example.wallet.shared.domain.model.PagedResult;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcWebhookDeliveryRepository implements WebhookDeliveryRepository {

    private static final String COLUMNS = """
            id, intent_id, event_id, event_type, http_status, delivery_status,
            attempt_count, error_message, created_at, updated_at
            """;

    private final JdbcClient jdbcClient;

    public JdbcWebhookDeliveryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public WebhookDelivery insert(
            UUID intentId,
            String eventId,
            String eventType,
            int httpStatus,
            String deliveryStatus,
            String errorMessage) {
        return jdbcClient
                .sql("""
                        INSERT INTO payment.webhook_deliveries
                            (intent_id, event_id, event_type, http_status, delivery_status, error_message)
                        VALUES (:intentId, :eventId, :eventType, :httpStatus, :deliveryStatus, :errorMessage)
                        RETURNING
                        """ + COLUMNS)
                .param("intentId", intentId)
                .param("eventId", eventId)
                .param("eventType", eventType)
                .param("httpStatus", httpStatus)
                .param("deliveryStatus", deliveryStatus)
                .param("errorMessage", errorMessage, Types.VARCHAR)
                .query(this::mapRow)
                .single();
    }

    @Override
    public Optional<WebhookDelivery> findById(UUID id) {
        return jdbcClient
                .sql("SELECT " + COLUMNS + " FROM payment.webhook_deliveries WHERE id = :id")
                .param("id", id)
                .query(this::mapRow)
                .optional();
    }

    @Override
    public WebhookDelivery recordRetry(UUID id, int httpStatus, String deliveryStatus, String errorMessage) {
        return jdbcClient
                .sql("""
                        UPDATE payment.webhook_deliveries
                        SET attempt_count = attempt_count + 1,
                            http_status = :httpStatus,
                            delivery_status = :deliveryStatus,
                            error_message = :errorMessage,
                            updated_at = NOW()
                        WHERE id = :id
                        RETURNING
                        """ + COLUMNS)
                .param("id", id)
                .param("httpStatus", httpStatus)
                .param("deliveryStatus", deliveryStatus)
                .param("errorMessage", errorMessage, Types.VARCHAR)
                .query(this::mapRow)
                .single();
    }

    @Override
    public PagedResult<WebhookDelivery> findRecent(int page, int size) {
        long total = jdbcClient
                .sql("SELECT COUNT(*) FROM payment.webhook_deliveries")
                .query(Long.class)
                .single();
        List<WebhookDelivery> items = jdbcClient
                .sql("SELECT " + COLUMNS + " FROM payment.webhook_deliveries ORDER BY created_at DESC, id DESC"
                        + " LIMIT :limit OFFSET :offset")
                .param("limit", size)
                .param("offset", (long) page * size)
                .query(this::mapRow)
                .list();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
        return new PagedResult<>(items, page, size, total, totalPages);
    }

    private WebhookDelivery mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new WebhookDelivery(
                rs.getObject("id", UUID.class),
                rs.getObject("intent_id", UUID.class),
                rs.getString("event_id"),
                rs.getString("event_type"),
                rs.getInt("http_status"),
                rs.getString("delivery_status"),
                rs.getInt("attempt_count"),
                rs.getString("error_message"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("updated_at", OffsetDateTime.class).toInstant());
    }
}
