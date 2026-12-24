package com.example.notification.adapter.in.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * This side of the event contracts in {@code docs/events}; the wallet's KafkaEventContractTest checks what it sends.
 * Together they catch a change that only one of the two made.
 */
class EventContractTest {

    private static final Path EVENTS = Path.of("..", "docs", "events");
    private static final String KEY = "ZGV2LW9ubHktbWVzc2FnZS1rZXktMzItYnl0ZXMhISE=";
    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final SchemaRegistry REGISTRY =
            SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);

    @Test
    void shouldReadTheExamplesAndRelyOnRequiredFieldsOnly() throws Exception {
        // senderName is optional; without it the notification says "Someone".
        assertReadable("wallet.transfer.completed", NotificationConsumers.TransferCompleted.class, "senderName");
        assertReadable("wallet.notification.requested", NotificationConsumers.NotificationRequested.class);
        assertReadable("wallet.email.requested", NotificationConsumers.EmailRequested.class);
    }

    @Test
    void shouldDecryptTheExampleForItsUserOnly() throws Exception {
        var event = JSON.readValue(
                Files.readString(EVENTS.resolve("examples/wallet.email.requested.v1.json")),
                NotificationConsumers.EmailRequested.class);
        EmailCipher cipher = new EmailCipher(KEY, "");

        var email = JSON.readValue(cipher.decrypt(event.userId(), event.content()), NotificationConsumers.Email.class);
        assertThat(email.toEmail()).isEqualTo("alice@example.com");
        assertThat(email.body()).contains("000000");

        UUID otherUser = UUID.randomUUID();
        assertThatThrownBy(() -> cipher.decrypt(otherUser, event.content()))
                .hasMessageContaining("cannot be decrypted");
        assertThatThrownBy(() -> cipher.decrypt(event.userId(), email.body())).hasMessageContaining("Unknown format");
        for (String bad : new String[] {"", "not base64!", "c2hvcnQ="}) {
            assertThatThrownBy(() -> new EmailCipher(bad, ""))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("MESSAGE_ENCRYPTION_KEY");
        }
    }

    @Test
    void shouldReadEmailsOfBothKeysWhileTheKeyIsReplaced() throws Exception {
        String newKey = Base64.getEncoder().encodeToString("a new message key with 32 bytes!".getBytes());
        var event = JSON.readValue(
                Files.readString(EVENTS.resolve("examples/wallet.email.requested.v1.json")),
                NotificationConsumers.EmailRequested.class);
        String legacy = "v1:" + event.content().substring(event.content().lastIndexOf(':') + 1);

        for (String content : new String[] {event.content(), legacy}) {
            assertThat(new EmailCipher(KEY, newKey).decrypt(event.userId(), content))
                    .contains("000000");
            assertThat(new EmailCipher(newKey, " " + KEY + " ").decrypt(event.userId(), content))
                    .contains("000000");
            EmailCipher finished = new EmailCipher(newKey, "");
            assertThatThrownBy(() -> finished.decrypt(event.userId(), content))
                    .hasMessageContaining("cannot be decrypted");
        }
    }

    private static void assertReadable(String topic, Class<? extends Record> type, String... optional)
            throws IOException, ReflectiveOperationException {
        JsonNode example = JSON.readTree(Files.readString(EVENTS.resolve("examples/" + topic + ".v1.json")));
        String schemaText = Files.readString(EVENTS.resolve(topic + ".v1.schema.json"));
        try (InputStream in = Files.newInputStream(EVENTS.resolve(topic + ".v1.schema.json"))) {
            Schema schema = REGISTRY.getSchema(in);
            assertThat(schema.validate(example)).as("%s example", topic).isEmpty();
        }

        Set<String> required = new HashSet<>(Set.of(optional));
        JSON.readTree(schemaText).get("required").forEach(field -> required.add(field.asString()));
        Record event = JSON.readValue(example.toString(), type);
        for (RecordComponent component : type.getRecordComponents()) {
            assertThat(required).as(topic).contains(component.getName());
            assertThat(component.getAccessor().invoke(event))
                    .as(topic + "." + component.getName())
                    .isNotNull();
        }
    }
}
