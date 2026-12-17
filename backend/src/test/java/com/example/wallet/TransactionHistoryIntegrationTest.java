package com.example.wallet;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.application.usecase.TopupUseCase;
import com.example.wallet.application.usecase.TransferUseCase;
import java.math.BigDecimal;
import java.time.Instant;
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
