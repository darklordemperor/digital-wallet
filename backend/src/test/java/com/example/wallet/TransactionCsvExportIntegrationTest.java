package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.transfer.application.usecase.TransferUseCase;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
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
class TransactionCsvExportIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TopupUseCase topupUseCase;

    @Autowired
    private TransferUseCase transferUseCase;

    @Test
    void exportShouldStreamAllMatchingRowsAsCsvNewestFirst() throws Exception {
        RegisteredUser alice = registerUser("csv-alice");
        RegisteredUser bob = registerUser("csv-bob");
        topupUseCase.execute(alice.userId(), "csv-t-" + UUID.randomUUID(), new BigDecimal("1000"), "req");
        transferUseCase.execute(
                alice.userId(),
                "csv-x-" + UUID.randomUUID(),
                bob.email(),
                new BigDecimal("250.50"),
                "=HYPERLINK(\"x\"), ข้าวมันไก่",
                "req");

        MvcResult result = mockMvc.perform(get("/api/v1/transactions/export.csv")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.accessToken()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string(
                                HttpHeaders.CONTENT_DISPOSITION,
                                org.hamcrest.Matchers.startsWith("attachment; filename=\"transactions-")))
                .andReturn();

        String csv = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿");
        String[] lines = csv.substring(1).split("\r\n");
        assertThat(lines).hasSize(3);
        assertThat(lines[0])
                .isEqualTo(
                        "created_at,type,direction,amount,balance_after,counterparty_email,note,reference_id,entry_id");
        // Newest first: the transfer, with the formula neutralized and the comma-containing note quoted.
        assertThat(lines[1])
                .contains(",TRANSFER_OUT,DEBIT,250.50,749.50," + bob.email() + ",")
                .contains("\"'=HYPERLINK(\"\"x\"\"), ข้าวมันไก่\"");
        assertThat(lines[2]).contains(",TOPUP,CREDIT,1000.00,1000.00,,,");
    }

    @Test
    void exportShouldApplyTypeFilterAndReturnHeaderOnlyWhenEmpty() throws Exception {
        RegisteredUser carol = registerUser("csv-carol");

        MvcResult result = mockMvc.perform(get("/api/v1/transactions/export.csv")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + carol.accessToken())
                        .param("type", "TRANSFER_IN"))
                .andExpect(status().isOk())
                .andReturn();

        String csv = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csv.substring(1).split("\r\n")).hasSize(1);
    }

    @Test
    void exportShouldRejectInvalidFiltersWithProblemDetail() throws Exception {
        RegisteredUser dave = registerUser("csv-dave");

        mockMvc.perform(get("/api/v1/transactions/export.csv")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + dave.accessToken())
                        .param("type", "NOPE"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/transactions/export.csv")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + dave.accessToken())
                        .param("from", "2026-12-18T00:00:00Z")
                        .param("to", "2026-12-01T00:00:00Z"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void exportShouldRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/transactions/export.csv")).andExpect(status().isUnauthorized());
    }

    private RegisteredUser registerUser(String prefix) throws Exception {
        String email = prefix + "-" + UUID.randomUUID() + "@example.com";
        String body = """
                {"email": "%s", "password": "StrongPassword123!", "fullName": "%s User"}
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
