package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.transfer.application.usecase.TransferUseCase;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class TransactionHistoryIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TopupUseCase topupUseCase;

    @Autowired
    private TransferUseCase transferUseCase;

    @Test
    void historyShouldFilterByTypeDateAndPaginateWithCounterpartyAndNote() throws Exception {
        RegisteredUser alice = registerUser("hist-alice");
        RegisteredUser bob = registerUser("hist-bob");

        Instant beforeAll = Instant.now().minusSeconds(5);
        topupUseCase.execute(alice.userId(), "k1-" + UUID.randomUUID(), new BigDecimal("1000.00"), "req-1");
        transferUseCase.execute(
                alice.userId(), "k2-" + UUID.randomUUID(), bob.email(), new BigDecimal("200.00"), "Dinner", "req-2");
        transferUseCase.execute(
                bob.userId(), "k3-" + UUID.randomUUID(), alice.email(), new BigDecimal("50.00"), "Refund", "req-3");
        Instant afterAll = Instant.now().plusSeconds(5);

        // Page 0, size 2 -> totalElements=3, totalPages=2, newest first (TRANSFER_IN from bob)
        mockMvc.perform(get("/api/v1/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.accessToken())
                        .param("page", "0")
                        .param("size", "2")
                        .param("from", beforeAll.toString())
                        .param("to", afterAll.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].entryType").value("TRANSFER_IN"))
                .andExpect(jsonPath("$.items[0].direction").value("CREDIT"))
                .andExpect(jsonPath("$.items[0].counterpartyEmail").value(bob.email()))
                .andExpect(jsonPath("$.items[0].note").value("Refund"))
                .andExpect(jsonPath("$.items[1].entryType").value("TRANSFER_OUT"))
                .andExpect(jsonPath("$.items[1].note").value("Dinner"));

        // Filter by type=TOPUP
        mockMvc.perform(get("/api/v1/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.accessToken())
                        .param("type", "TOPUP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].entryType").value("TOPUP"))
                .andExpect(jsonPath("$.items[0].amount").value(1000.00));

        // Invalid type -> 400 ProblemDetail
        mockMvc.perform(get("/api/v1/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.accessToken())
                        .param("type", "INVALID_TYPE"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void feedShouldWalkAllRowsWithKeysetCursorWithoutRepeatsEvenWhenNewRowsArrive() throws Exception {
        RegisteredUser carol = registerUser("feed-carol");
        for (int i = 1; i <= 5; i++) {
            topupUseCase.execute(carol.userId(), "feed-" + UUID.randomUUID(), new BigDecimal(i + ".00"), "req");
        }

        JsonNode first = feedPage(carol, null, 2);
        assertThat(first.get("items")).hasSize(2);
        assertThat(first.get("hasMore").asBoolean()).isTrue();
        assertThat(first.get("items").get(0).get("amount").decimalValue()).isEqualByComparingTo("5.00");

        // A new row arriving between pages must not shift or repeat the following pages (OFFSET would).
        topupUseCase.execute(carol.userId(), "feed-" + UUID.randomUUID(), new BigDecimal("99.00"), "req");

        List<String> amounts = new ArrayList<>();
        first.get("items")
                .forEach(item -> amounts.add(
                        item.get("amount").decimalValue().stripTrailingZeros().toPlainString()));
        String cursor = first.get("nextCursor").asText();
        while (cursor != null) {
            JsonNode page = feedPage(carol, cursor, 2);
            page.get("items")
                    .forEach(item -> amounts.add(item.get("amount")
                            .decimalValue()
                            .stripTrailingZeros()
                            .toPlainString()));
            cursor = page.get("hasMore").asBoolean() ? page.get("nextCursor").asText() : null;
            if (cursor == null) {
                assertThat(page.get("nextCursor").isNull()).isTrue();
            }
        }
        assertThat(amounts).containsExactly("5", "4", "3", "2", "1");

        mockMvc.perform(get("/api/v1/transactions/feed")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + carol.accessToken())
                        .param("cursor", "not-a-cursor"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    private JsonNode feedPage(RegisteredUser user, String cursor, int limit) throws Exception {
        var request = get("/api/v1/transactions/feed")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                .param("limit", String.valueOf(limit));
        if (cursor != null) {
            request = request.param("cursor", cursor);
        }
        MvcResult result = mockMvc.perform(request).andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private RegisteredUser registerUser(String prefix) throws Exception {
        String email = prefix + "-" + UUID.randomUUID() + "@example.com";
        String body = """
                {
                  "email": "%s",
                  "password": "StrongPassword123!",
                  "fullName": "%s User"
                }
                """.formatted(email, prefix);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new RegisteredUser(
                UUID.fromString(json.get("user").get("id").asText()),
                email,
                json.get("accessToken").asText());
    }

    private record RegisteredUser(UUID userId, String email, String accessToken) {}
}
