package com.example.wallet.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Keeps {@link ApiErrorCode} (and so the OpenAPI enum and the frontend union) in sync with the codes the code base
 * actually returns, by scanning the sources that create ProblemDetails or domain exceptions.
 */
class ApiErrorCodeCatalogTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "example", "wallet");
    private static final Path EXCEPTIONS = Path.of("domain", "exception");
    // The optional backslash also matches codes inside hand-written JSON strings (\"code\":\"RATE_LIMITED\").
    private static final Pattern UPPER_LITERAL = Pattern.compile("\"([A-Z][A-Z0-9]*(?:_[A-Z0-9]+)+|[A-Z]{4,})\\\\?\"");
    /** Exceptions whose first constructor argument is the code. */
    private static final Pattern CODE_ARGUMENT =
            Pattern.compile("new (?:ResourceNotFoundException|MfaStateException|MfaException|RecipientLimitException"
                    + "|ScheduledTransferStateException|TransferReversalException|TransferOtpException)"
                    + "\\(\\s*\"([A-Z_]+)\"");
    /** Upper-case literals in the scanned files that are not error codes. */
    private static final Set<String> NOT_CODES = Set.of("ADMIN", "USER", "POST");

    @Test
    void catalogShouldListExactlyTheCodesTheApiReturns() throws IOException {
        Set<String> used = new TreeSet<>();
        // Every module has its own domain/exception package.
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(p -> p.getParent().endsWith(EXCEPTIONS)).toList()) {
                collect(UPPER_LITERAL, read(file), used);
            }
        }
        for (Path file : List.of(
                MAIN.resolve(Path.of("adapter", "in", "web", "GlobalExceptionHandler.java")),
                MAIN.resolve(Path.of("config", "RateLimitFilter.java")),
                MAIN.resolve(Path.of("config", "SecurityConfig.java")))) {
            collect(UPPER_LITERAL, read(file), used);
        }
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                collect(CODE_ARGUMENT, read(file), used);
            }
        }
        used.removeAll(NOT_CODES);

        Set<String> catalog =
                Arrays.stream(ApiErrorCode.values()).map(Enum::name).collect(Collectors.toCollection(TreeSet::new));

        assertThat(catalog)
                .as("codes returned by the API but missing from ApiErrorCode")
                .containsAll(used);
        assertThat(used)
                .as("ApiErrorCode entries that nothing returns any more")
                .containsAll(catalog);
    }

    @Test
    void statusesShouldBeErrorStatuses() {
        assertThat(ApiErrorCode.values())
                .allSatisfy(code -> assertThat(code.status()).isBetween(400, 599));
    }

    private static void collect(Pattern pattern, String source, Set<String> into) {
        Matcher matcher = pattern.matcher(source);
        while (matcher.find()) {
            into.add(matcher.group(1));
        }
    }

    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8);
    }
}
