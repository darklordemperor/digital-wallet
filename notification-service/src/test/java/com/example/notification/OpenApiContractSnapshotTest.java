package com.example.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The API must equal the reviewed description in {@code docs/openapi-notification.json}, from which the frontend types
 * are generated. After an intended change:
 *
 * <pre>
 * ./mvnw test -Dtest=OpenApiContractSnapshotTest -Dopenapi.snapshot.update=true
 * cd ../frontend &amp;&amp; npm run api:generate
 * </pre>
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {"springdoc.api-docs.enabled=true", "springdoc.writer-with-order-by-keys=true"})
@AutoConfigureMockMvc
class OpenApiContractSnapshotTest {

    private static final Path SNAPSHOT = Path.of("..", "docs", "openapi-notification.json");
    private static final ObjectMapper JSON =
            JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

    @Autowired
    private MockMvc mockMvc;

    @Test
    void apiShouldMatchTheReviewedSnapshot() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        ObjectNode current = (ObjectNode) JSON.readTree(body);
        current.remove("servers");

        if (Boolean.getBoolean("openapi.snapshot.update")) {
            Files.writeString(SNAPSHOT, JSON.writeValueAsString(current).replace("\r\n", "\n") + "\n");
            return;
        }
        assertThat(current)
                .as("API differs from %s; see the comment of this test to update it", SNAPSHOT)
                .isEqualTo(JSON.readTree(Files.readString(SNAPSHOT)));
    }
}
