package com.example.wallet;

import com.example.wallet.shared.adapter.out.crypto.AesGcm;
import java.nio.charset.StandardCharsets;
import java.util.function.Predicate;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads the emails this application asked for, as the notification service would. */
final class OutboxEmails {

    /** The key in config/application.yml and in the example in docs/events. */
    private static final AesGcm CIPHER =
            new AesGcm("dev-only-message-key-32-bytes!!!".getBytes(StandardCharsets.UTF_8));

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private OutboxEmails() {}

    static String latestBody(JdbcClient jdbcClient, Predicate<String> subject) {
        return jdbcClient
                .sql("SELECT payload::text FROM shared.outbox_events WHERE event_type = 'wallet.email.requested'"
                        + " ORDER BY created_at DESC LIMIT 50")
                .query(String.class)
                .list()
                .stream()
                .map(OutboxEmails::decrypt)
                .filter(email -> subject.test(email.get("subject").asString()))
                .findFirst()
                .orElseThrow()
                .get("body")
                .asString();
    }

    static JsonNode decrypt(String payload) {
        JsonNode event = JSON.readTree(payload);
        return JSON.readTree(CIPHER.decrypt(
                event.get("content").asString(), event.get("userId").asString().getBytes(StandardCharsets.UTF_8)));
    }
}
