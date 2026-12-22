package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.notification.api.EmailSender;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.reporting.adapter.in.kafka.DailySummaryConsumer;
import com.example.wallet.shared.adapter.in.kafka.TransferCompletedEvent;
import com.example.wallet.transfer.api.TransferResult;
import com.example.wallet.transfer.api.TransferReversal;
import com.example.wallet.transfer.application.usecase.ReverseTransferUseCase;
import com.example.wallet.transfer.application.usecase.TransferUseCase;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Event contracts in {@code docs/events/}: the outbox payloads the producers really write must validate
 * against the published JSON Schema, and every consumer must be able to read the documented example and
 * only rely on fields the schema requires.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class KafkaEventContractTest {

    private static final Path EVENTS = Path.of("..", "docs", "events");
    private static final SchemaRegistry REGISTRY =
            SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);

    @Autowired
    private TransferUseCase transferUseCase;

    @Autowired
    private ReverseTransferUseCase reverseTransferUseCase;

    @Autowired
    private TopupUseCase topupUseCase;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private EmailSender emailSender;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void producedOutboxPayloadsShouldMatchThePublishedSchemas() throws IOException {
        User sender = newUser("contract-sender");
        User recipient = newUser("contract-recipient");
        topupUseCase.execute(sender.id(), "contract-" + UUID.randomUUID(), new BigDecimal("500.00"), "req");

        TransferResult transfer = transferUseCase.execute(
                sender.id(),
                "contract-" + UUID.randomUUID(),
                recipient.email(),
                new BigDecimal("120.50"),
                "Note \"quoted\"",
                "req");
        TransferReversal reversal = reverseTransferUseCase.reverse(
                sender.id(), transfer.transferId(), "contract test", "contract-" + UUID.randomUUID(), "req");

        assertValid("wallet.transfer.completed", outboxPayload("wallet.transfer.completed", transfer.transferId()));
        assertValid("wallet.transfer.reversed", outboxPayload("wallet.transfer.reversed", reversal.id()));
        assertValid("wallet.notification.requested", outboxPayload("wallet.notification.requested", recipient.id()));
        emailSender.send(recipient.id(), recipient.email(), "Subject \"quoted\"", "Line 1\nLine 2");
        String email = outboxPayload("wallet.email.requested", recipient.id());
        assertValid("wallet.email.requested", email);
        assertThat(email).doesNotContain("Subject", "Line 1", recipient.email());
        assertThat(OutboxEmails.decrypt(email).get("body").asString()).isEqualTo("Line 1\nLine 2");
        // The example the notification service is tested with uses the same format.
        assertThat(OutboxEmails.decrypt(readExample("wallet.email.requested").toString())
                        .get("subject")
                        .asString())
                .isEqualTo("Your transfer code (ref ABCD)");
    }

    @Test
    void schemasShouldRejectDriftedPayloads() throws IOException {
        JsonNode example = readExample("wallet.transfer.completed");
        Schema schema = schema("wallet.transfer.completed");

        assertThat(schema.validate(example)).isEmpty();
        assertThat(schema.validate(objectMapper.readTree(example.toString().replace("\"250.00\"", "250.0"))))
                .as("amount as a JSON number")
                .isNotEmpty();
        assertThat(schema.validate(objectMapper.readTree(example.toString().replace("\"THB\"", "\"thb\""))))
                .isNotEmpty();
        assertThat(schema.validate(objectMapper.readTree(example.toString().replace("{", "{\"unexpected\":1,"))))
                .as("unknown property")
                .isNotEmpty();
        assertThat(schema.validate(objectMapper.readTree(example.toString().replace("\"transferId\"", "\"id\""))))
                .as("renamed property")
                .isNotEmpty();
    }

    @Test
    void consumersShouldReadTheExamplesAndOnlyUseRequiredFields() throws IOException {
        assertConsumerCompatible("wallet.transfer.completed", TransferCompletedEvent.class);
        assertConsumerCompatible("wallet.transfer.reversed", DailySummaryConsumer.TransferReversedEvent.class);
    }

    private void assertConsumerCompatible(String topic, Class<? extends Record> consumerType) throws IOException {
        JsonNode example = readExample(topic);
        assertThat(schema(topic).validate(example)).as("%s example", topic).isEmpty();

        Record parsed = objectMapper.readValue(example.toString(), consumerType);
        Set<String> required = new HashSet<>();
        try (InputStream in = Files.newInputStream(EVENTS.resolve(topic + ".v1.schema.json"))) {
            objectMapper.readTree(in).get("required").forEach(node -> required.add(node.asText()));
        }
        List<String> consumerFields = Arrays.stream(consumerType.getRecordComponents())
                .map(RecordComponent::getName)
                .toList();
        assertThat(required)
                .as("%s consumer %s reads only required fields", topic, consumerType.getSimpleName())
                .containsAll(consumerFields);
        for (RecordComponent component : consumerType.getRecordComponents()) {
            try {
                assertThat(component.getAccessor().invoke(parsed))
                        .as(component.getName())
                        .isNotNull();
            } catch (ReflectiveOperationException ex) {
                throw new AssertionError(ex);
            }
        }
    }

    private void assertValid(String topic, String payload) throws IOException {
        List<Error> errors = schema(topic).validate(objectMapper.readTree(payload));
        assertThat(errors).as("%s payload %s", topic, payload).isEmpty();
    }

    private String outboxPayload(String eventType, UUID aggregateId) {
        return jdbcClient
                .sql("SELECT payload::text FROM shared.outbox_events WHERE event_type = :type AND aggregate_id = :id")
                .param("type", eventType)
                .param("id", aggregateId)
                .query(String.class)
                .single();
    }

    private static Schema schema(String topic) throws IOException {
        try (InputStream in = Files.newInputStream(EVENTS.resolve(topic + ".v1.schema.json"))) {
            return REGISTRY.getSchema(in);
        }
    }

    private JsonNode readExample(String topic) throws IOException {
        try (InputStream in = Files.newInputStream(EVENTS.resolve("examples").resolve(topic + ".v1.json"))) {
            return objectMapper.readTree(in);
        }
    }

    private User newUser(String prefix) {
        User user = userRepository.insert(prefix + "-" + UUID.randomUUID() + "@example.com", "hash", "Contract User");
        walletRepository.insert(user.id());
        return user;
    }
}
