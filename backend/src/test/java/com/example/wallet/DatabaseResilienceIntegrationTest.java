package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

/**
 * lock_timeout turns "wait forever behind a stuck transaction" into a fast, retryable 503 DATABASE_BUSY. Nothing is
 * written by the failed attempt, so retrying with the same Idempotency-Key applies the top-up exactly once.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = DatabaseResilienceIntegrationTest.SHORT_LOCK_TIMEOUT)
@AutoConfigureMockMvc
class DatabaseResilienceIntegrationTest {

    static final String SHORT_LOCK_TIMEOUT = "spring.datasource.hikari.connection-init-sql="
            + "SET statement_timeout = '30s'; SET lock_timeout = '500ms'";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Test
    void lockHeldByAnotherTransactionShouldGiveRetryable503AndRetryAppliesOnce() throws Exception {
        String email = "db-busy-" + UUID.randomUUID() + "@example.com";
        String body = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email
                                + "\",\"password\":\"StrongPass123!\",\"fullName\":\"Busy Test\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String bearer =
                "Bearer " + objectMapper.readTree(body).get("accessToken").asString();
        UUID walletId =
                UUID.fromString(objectMapper.readTree(body).get("walletId").asString());
        String key = "busy-" + UUID.randomUUID();

        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CompletableFuture<Void> holder =
                CompletableFuture.runAsync(() -> transactionTemplate.executeWithoutResult(tx -> {
                    jdbcClient
                            .sql("SELECT id FROM ledger.wallets WHERE id = :id FOR UPDATE")
                            .param("id", walletId)
                            .query(UUID.class)
                            .single();
                    locked.countDown();
                    try {
                        release.await(10, TimeUnit.SECONDS);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                }));
        assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();

        try {
            mockMvc.perform(topup(bearer, key))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(header().string(HttpHeaders.RETRY_AFTER, "1"))
                    .andExpect(jsonPath("$.code").value("DATABASE_BUSY"))
                    .andExpect(jsonPath("$.requestId").isNotEmpty());
        } finally {
            release.countDown();
            holder.get(10, TimeUnit.SECONDS);
        }

        mockMvc.perform(topup(bearer, key)).andExpect(status().isCreated());
        mockMvc.perform(topup(bearer, key)).andExpect(status().isCreated());
        BigDecimal balance = jdbcClient
                .sql("SELECT balance FROM ledger.wallets WHERE id = :id")
                .param("id", walletId)
                .query(BigDecimal.class)
                .single();
        assertThat(balance).isEqualByComparingTo("75.00");
    }

    private static org.springframework.test.web.servlet.RequestBuilder topup(String bearer, String key) {
        return post("/api/v1/topups")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":75.00}");
    }
}
