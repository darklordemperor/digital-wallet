package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.shared.config.KafkaConfig;
import io.micrometer.tracing.propagation.Propagator;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** One trace id from the HTTP request, through the outbox row, to the Kafka record the consumers receive. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTracing
class TracingPropagationIntegrationTest {

    private static final String HEX32 = "[0-9a-f]{32}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TopupUseCase topupUseCase;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private Propagator propagator;

    @Autowired
    private ConsumerFactory<String, String> consumerFactory;

    @Test
    void consumersShouldContinueTracesAlsoWithoutAnExporter() {
        assertThat(propagator.fields()).contains("traceparent");
    }

    @Test
    void securityErrorsShouldIncludeTheServerTraceId() throws Exception {
        var response = mockMvc.perform(get("/api/v1/transactions"))
                .andExpect(status().isUnauthorized())
                .andReturn()
                .getResponse();
        String traceId = response.getHeader("X-Trace-Id");
        assertThat(traceId).matches(HEX32);
        assertThat(objectMapper
                        .readTree(response.getContentAsString())
                        .path("traceId")
                        .asText())
                .isEqualTo(traceId);
    }

    @Test
    void errorResponsesShouldCarryTheTraceIdInHeaderAndProblemDetail() throws Exception {
        JsonNode user = register("trace-error");

        MvcResult result = mockMvc.perform(get("/api/v1/transactions")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + user.get("accessToken").asText())
                        .param("type", "NOT_A_TYPE"))
                .andExpect(status().isBadRequest())
                .andReturn();

        String headerTraceId = result.getResponse().getHeader("X-Trace-Id");
        assertThat(headerTraceId).matches(HEX32);
        JsonNode problem = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(problem.get("traceId").asText()).isEqualTo(headerTraceId);
    }

    @Test
    void transferTraceShouldContinueThroughTheOutboxToKafka() throws Exception {
        JsonNode sender = register("trace-sender");
        JsonNode recipient = register("trace-recipient");
        topupUseCase.execute(
                UUID.fromString(sender.get("user").get("id").asText()),
                "trace-" + UUID.randomUUID(),
                new BigDecimal("300.00"),
                "req");

        try (Consumer<String, String> consumer =
                consumerFactory.createConsumer("trace-verifier-" + UUID.randomUUID(), "")) {
            consumer.subscribe(List.of(KafkaConfig.TRANSFER_COMPLETED_TOPIC));
            consumer.poll(Duration.ofMillis(200));

            MvcResult result = mockMvc.perform(post("/api/v1/transfers")
                            .header(
                                    HttpHeaders.AUTHORIZATION,
                                    "Bearer " + sender.get("accessToken").asText())
                            .header("Idempotency-Key", "trace-" + UUID.randomUUID())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"recipientEmail": "%s", "amount": 42.00}
                                    """.formatted(
                                            recipient.get("user").get("email").asText())))
                    .andExpect(status().isCreated())
                    .andReturn();
            String traceId = result.getResponse().getHeader("X-Trace-Id");
            String transferId = objectMapper
                    .readTree(result.getResponse().getContentAsString())
                    .get("transferId")
                    .asText();
            assertThat(traceId).matches(HEX32);

            String stored = jdbcClient
                    .sql("SELECT trace_parent FROM shared.outbox_events WHERE aggregate_id = :id")
                    .param("id", UUID.fromString(transferId))
                    .query(String.class)
                    .single();
            assertThat(stored).matches("00-" + traceId + "-[0-9a-f]{16}-0[01]");

            String recordTraceParent = null;
            long deadline = System.currentTimeMillis() + 20_000;
            while (recordTraceParent == null && System.currentTimeMillis() < deadline) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    Header header = record.headers().lastHeader("traceparent");
                    if (transferId.equals(record.key()) && header != null) {
                        recordTraceParent = new String(header.value(), StandardCharsets.UTF_8);
                    }
                }
            }
            assertThat(recordTraceParent)
                    .as("Kafka record continues the request trace (new producer span id)")
                    .startsWith("00-" + traceId + "-")
                    .isNotEqualTo(stored);
        }
    }

    private JsonNode register(String prefix) throws Exception {
        String email = prefix + "-" + UUID.randomUUID() + "@example.com";
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "StrongPassword123!", "fullName": "Trace User"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
