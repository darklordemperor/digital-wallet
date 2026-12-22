package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * API contract guard: the generated OpenAPI document must equal the reviewed snapshot in {@code docs/openapi.json}.
 * Any change fails the build with a summary that flags breaking changes (removed operations, removed response
 * properties, new required request properties) separately from additive ones.
 *
 * <p>After reviewing an intended change, refresh the snapshot and regenerate the frontend types:
 *
 * <pre>
 * ./mvnw test -Dtest=OpenApiContractSnapshotTest -Dopenapi.snapshot.update=true
 * cd ../frontend &amp;&amp; npm run api:generate
 * </pre>
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "springdoc.api-docs.enabled=true")
// The docs endpoint is only public in the dev profile; this test reads it without the security filters.
@AutoConfigureMockMvc(addFilters = false)
class OpenApiContractSnapshotTest {

    private static final Path SNAPSHOT = Path.of("..", "docs", "openapi.json");
    private static final ObjectMapper JSON =
            JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

    @Autowired
    private MockMvc mockMvc;

    @Test
    void generatedOpenApiShouldMatchReviewedSnapshot() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        JsonNode current = normalize(JSON.readTree(body));
        String currentText = JSON.writeValueAsString(current) + "\n";

        if (Boolean.getBoolean("openapi.snapshot.update")) {
            Files.createDirectories(SNAPSHOT.getParent());
            Files.writeString(SNAPSHOT, currentText, StandardCharsets.UTF_8);
            return;
        }

        assertThat(SNAPSHOT)
                .as("Missing %s. Create it with -Dopenapi.snapshot.update=true", SNAPSHOT.toAbsolutePath())
                .exists();
        JsonNode snapshot = normalize(JSON.readTree(readSnapshot()));
        if (!snapshot.equals(current)) {
            throw new AssertionError(describeDiff(snapshot, current));
        }
    }

    private static String readSnapshot() throws IOException {
        return Files.readString(SNAPSHOT, StandardCharsets.UTF_8);
    }

    /** Sorts object keys recursively and drops the environment-specific {@code servers} block. */
    private static JsonNode normalize(JsonNode node) {
        if (node.isObject()) {
            ObjectNode sorted = JsonNodeFactory.instance.objectNode();
            Map<String, JsonNode> fields = new TreeMap<>();
            for (Map.Entry<String, JsonNode> entry : node.properties()) {
                fields.put(entry.getKey(), entry.getValue());
            }
            fields.remove("servers");
            fields.forEach((key, value) -> sorted.set(key, normalize(value)));
            return sorted;
        }
        if (node.isArray()) {
            ArrayNode array = JsonNodeFactory.instance.arrayNode();
            for (Iterator<JsonNode> it = node.iterator(); it.hasNext(); ) {
                array.add(normalize(it.next()));
            }
            return array;
        }
        return node;
    }

    private static String describeDiff(JsonNode before, JsonNode after) {
        List<String> breaking = new ArrayList<>();
        List<String> additive = new ArrayList<>();

        TreeSet<String> beforeOps = operations(before);
        TreeSet<String> afterOps = operations(after);
        beforeOps.stream().filter(op -> !afterOps.contains(op)).forEach(op -> breaking.add("removed operation " + op));
        afterOps.stream().filter(op -> !beforeOps.contains(op)).forEach(op -> additive.add("added operation " + op));

        JsonNode beforeSchemas = before.path("components").path("schemas");
        JsonNode afterSchemas = after.path("components").path("schemas");
        for (String name : beforeSchemas.propertyNames()) {
            if (!afterSchemas.has(name)) {
                breaking.add("removed schema " + name);
                continue;
            }
            JsonNode oldProps = beforeSchemas.get(name).path("properties");
            JsonNode newProps = afterSchemas.get(name).path("properties");
            for (String prop : oldProps.propertyNames()) {
                if (!newProps.has(prop)) {
                    breaking.add("removed property " + name + "." + prop);
                } else if (!oldProps.get(prop)
                        .path("type")
                        .equals(newProps.get(prop).path("type"))) {
                    breaking.add("changed type of " + name + "." + prop);
                }
            }
            for (String prop : newProps.propertyNames()) {
                if (!oldProps.has(prop)) {
                    additive.add("added property " + name + "." + prop);
                }
            }
            TreeSet<String> oldRequired = texts(beforeSchemas.get(name).path("required"));
            for (String required : texts(afterSchemas.get(name).path("required"))) {
                if (!oldRequired.contains(required)) {
                    breaking.add("newly required " + name + "." + required);
                }
            }
        }
        for (String name : afterSchemas.propertyNames()) {
            if (!beforeSchemas.has(name)) {
                additive.add("added schema " + name);
            }
        }

        StringBuilder message = new StringBuilder("OpenAPI contract differs from docs/openapi.json.\n");
        if (!breaking.isEmpty()) {
            message.append("BREAKING changes (update backend DTOs, frontend models and PROGRESS.md together):\n");
            breaking.forEach(line -> message.append("  - ").append(line).append('\n'));
        }
        if (!additive.isEmpty()) {
            message.append("Additive changes:\n");
            additive.forEach(line -> message.append("  + ").append(line).append('\n'));
        }
        if (breaking.isEmpty() && additive.isEmpty()) {
            message.append("Other changes (descriptions, formats, parameters); diff the files to review.\n");
        }
        message.append("If intended: ./mvnw test -Dtest=OpenApiContractSnapshotTest -Dopenapi.snapshot.update=true")
                .append(" && (cd ../frontend && npm run api:generate)");
        return message.toString();
    }

    private static TreeSet<String> operations(JsonNode document) {
        TreeSet<String> operations = new TreeSet<>();
        JsonNode paths = document.path("paths");
        for (String path : paths.propertyNames()) {
            for (String method : paths.get(path).propertyNames()) {
                operations.add(method.toUpperCase(java.util.Locale.ROOT) + " " + path);
            }
        }
        return operations;
    }

    private static TreeSet<String> texts(JsonNode array) {
        TreeSet<String> values = new TreeSet<>();
        array.forEach(value -> values.add(value.asString()));
        return values;
    }
}
