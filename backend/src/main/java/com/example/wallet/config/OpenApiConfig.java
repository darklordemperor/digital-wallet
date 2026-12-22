package com.example.wallet.config;

import com.example.wallet.adapter.in.web.ApiErrorCode;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String BEARER_SCHEME_NAME = "bearerAuth";
    static final String PROBLEM_SCHEMA = "ProblemDetail";
    private static final String PROBLEM_JSON = "application/problem+json";

    @Bean
    OpenAPI walletOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Digital Wallet API")
                        .version("v1")
                        .description("Simulated digital wallet REST API demonstrating concurrency-safe ledger ops."))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(
                                BEARER_SCHEME_NAME,
                                new SecurityScheme()
                                        .name(BEARER_SCHEME_NAME)
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")));
    }

    /**
     * Documents the error contract: an RFC 9457 {@code ProblemDetail} schema whose {@code code} is the
     * {@link ApiErrorCode} enum, and the error responses every operation can return (application/problem+json).
     */
    @Bean
    OpenApiCustomizer problemDetailCustomizer() {
        return openApi -> {
            openApi.getComponents().addSchemas(PROBLEM_SCHEMA, problemDetailSchema());
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths()
                    .forEach((path, item) -> item.readOperationsMap()
                            .forEach((method, operation) -> addErrorResponses(path, method, operation)));
        };
    }

    private static void addErrorResponses(String path, PathItem.HttpMethod method, Operation operation) {
        Map<String, String> errors = new LinkedHashMap<>();
        errors.put("400", "Invalid request (VALIDATION_ERROR, MISSING_HEADER, MISSING_PARAMETER)");
        errors.put("401", "Not authenticated or credentials rejected");
        errors.put("403", "Not allowed, or a 2FA / email one-time code is required or wrong");
        if (path.contains("{")) {
            errors.put("404", "Resource not found");
        }
        if (method != PathItem.HttpMethod.GET) {
            errors.put("409", "Conflict (duplicate, Idempotency-Key reuse, already reversed)");
            errors.put("422", "Business rule violated (balance, limit, frozen wallet, state)");
        }
        errors.put("429", "Rate limited; see Retry-After");
        errors.put("500", "Unexpected error; quote requestId");
        errors.put("503", "Database unavailable or busy; retry after Retry-After");

        ApiResponses responses = operation.getResponses() == null ? new ApiResponses() : operation.getResponses();
        errors.forEach((status, description) -> {
            if (!responses.containsKey(status)) {
                responses.addApiResponse(
                        status,
                        new ApiResponse()
                                .description(description)
                                .content(new Content()
                                        .addMediaType(
                                                PROBLEM_JSON,
                                                new MediaType()
                                                        .schema(new Schema<>()
                                                                .$ref("#/components/schemas/" + PROBLEM_SCHEMA)))));
            }
        });
        operation.setResponses(responses);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Schema<?> problemDetailSchema() {
        Schema code = typed("string")
                .description("Machine-readable error code; branch on this, not on detail")
                .example(ApiErrorCode.VALIDATION_ERROR.name());
        code.setEnum(Arrays.stream(ApiErrorCode.values()).map(Enum::name).toList());
        return typed("object")
                .description("RFC 9457 problem details with the wallet's code and requestId")
                .addProperty("type", typed("string").format("uri"))
                .addProperty("title", typed("string"))
                .addProperty("status", typed("integer").format("int32"))
                .addProperty("detail", typed("string").description("Human-readable explanation"))
                .addProperty("instance", typed("string").format("uri"))
                .addProperty("code", code)
                .addProperty(
                        "requestId",
                        typed("string").description("Matches the X-Request-Id header and the server log line"))
                .addProperty(
                        "traceId",
                        typed("string").description("Distributed trace id (X-Trace-Id header) when tracing is on"))
                .addProperty(
                        "errors",
                        typed("object")
                                .description("Field -> message, for VALIDATION_ERROR on request bodies")
                                .additionalProperties(typed("string")))
                .required(List.of("status", "code"));
    }

    /** OpenAPI 3.1 reads {@code types}; 3.0 reads {@code type}. Set both. */
    private static Schema<Object> typed(String type) {
        Schema<Object> schema = new Schema<>();
        schema.setType(type);
        schema.setTypes(Set.of(type));
        return schema;
    }
}
