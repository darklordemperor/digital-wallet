package com.example.wallet;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * With Redis unreachable (nothing listens on port 1), readiness and liveness stay UP so orchestration keeps the API
 * serving (rate limiting fails open / degrades), while the full health view and the "dependencies" group report it.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(
        properties = {
            "management.health.redis.enabled=true",
            "spring.data.redis.host=127.0.0.1",
            "spring.data.redis.port=1",
            "spring.data.redis.connect-timeout=300ms"
        })
@AutoConfigureMockMvc
class HealthProbesIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void redisOutageShouldNotFailReadinessOrLiveness() throws Exception {
        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void redisOutageShouldStillBeVisibleToOperators() throws Exception {
        mockMvc.perform(get("/actuator/health/dependencies"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"));
        mockMvc.perform(get("/actuator/health")).andExpect(status().isServiceUnavailable());
    }
}
