package com.example.wallet;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(
        properties = {
            "wallet.rate-limit.enabled=true",
            "wallet.rate-limit.auth-per-minute=3",
            "wallet.rate-limit.transfer-per-minute=2"
        })
@AutoConfigureMockMvc
class RateLimitIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void loginShouldBeLimitedPerClientIp() throws Exception {
        String body = """
                {"email": "nobody@example.com", "password": "WrongPassword123!"}
                """;
        // Failed logins still spend the budget: that is the point of brute-force protection.
        for (int i = 0; i < 3; i++) {
            perform(fromIp(post("/api/v1/auth/login"), "10.0.0.1"), body).andExpect(status().isUnauthorized());
        }

        perform(fromIp(post("/api/v1/auth/login"), "10.0.0.1"), body)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(jsonPath("$.status").value(429));

        // Another client IP has its own budget.
        perform(fromIp(post("/api/v1/auth/login"), "10.0.0.9"), body).andExpect(status().isUnauthorized());
    }

    @Test
    void transfersShouldBeLimitedPerUserNotPerIp() throws Exception {
        String aliceToken = registerFrom("10.0.0.2");
        String bobToken = registerFrom("10.0.0.3");
        String transferBody = """
                {"recipientEmail": "nobody-%s@example.com", "amount": 1.00}
                """.formatted(UUID.randomUUID());

        // Alice's first two calls pass the limiter (and fail later with 404, which is fine here).
        for (int i = 0; i < 2; i++) {
            perform(transfer(aliceToken), transferBody).andExpect(status().isNotFound());
        }
        perform(transfer(aliceToken), transferBody)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));

        // Same IP, different user: not affected.
        perform(transfer(bobToken), transferBody).andExpect(status().isNotFound());
    }

    private MockHttpServletRequestBuilder transfer(String accessToken) {
        return fromIp(post("/api/v1/transfers"), "10.0.0.4")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .header("Idempotency-Key", "rl-" + UUID.randomUUID());
    }

    private String registerFrom(String ip) throws Exception {
        String body = """
                {"email": "rl-%s@example.com", "password": "StrongPassword123!", "fullName": "Rate Limited"}
                """.formatted(UUID.randomUUID());
        MvcResult result = perform(fromIp(post("/api/v1/auth/register"), ip), body)
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("accessToken")
                .asText();
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static MockHttpServletRequestBuilder fromIp(MockHttpServletRequestBuilder builder, String ip) {
        return builder.with(request -> {
            request.setRemoteAddr(ip);
            return request;
        });
    }
}
