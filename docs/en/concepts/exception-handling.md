# Controller advice and exception handling

**English** · [ภาษาไทย](../../th/concepts/exception-handling.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Requests and errors

## Why do two bad requests lead to different error codes?

A missing header and an invalid amount need different fixes. The shared [controller advice](../../../backend/src/main/java/com/example/wallet/config/web/GlobalExceptionHandler.java#L58-L59) selects a handler by exception type so controllers can use the same error format without duplicating response logic.

```mermaid
flowchart TD
    N0["MVC failure"] --> N1["Missing required header"] --> N2["MISSING_HEADER"] --> N3["HTTP 400"]
    N0 --> N4["Invalid body"] --> N5["VALIDATION_ERROR"] --> N3
```

## How the wallet implements it

[GlobalExceptionHandler.java · L74–88](../../../backend/src/main/java/com/example/wallet/config/web/GlobalExceptionHandler.java#L74-L88)

```java
@ExceptionHandler(MethodArgumentNotValidException.class)
ProblemDetail handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
    Map<String, String> fieldErrors = new LinkedHashMap<>();
    for (FieldError error : ex.getBindingResult().getFieldErrors()) {
        fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
    }
    ProblemDetail detail = buildProblem(
            HttpStatus.BAD_REQUEST,
            "validation-error",
            "Validation Failed",
            "One or more fields are invalid.",
            "VALIDATION_ERROR",
            request);
    detail.setProperty("errors", fieldErrors);
    return detail;
```

When body validation raises `MethodArgumentNotValidException`, the handler collects the first message for each field. It attaches that map to the problem response so the UI can identify which input needs attention.

[GlobalExceptionHandler.java · L201–210](../../../backend/src/main/java/com/example/wallet/config/web/GlobalExceptionHandler.java#L201-L210)

```java
@ExceptionHandler(MissingRequestHeaderException.class)
ProblemDetail handleMissingHeader(MissingRequestHeaderException ex, HttpServletRequest request) {
    return buildProblem(
            HttpStatus.BAD_REQUEST,
            "missing-header",
            "Missing Request Header",
            "Required header '" + ex.getHeaderName() + "' is missing.",
            "MISSING_HEADER",
            request);
}
```

A required header that was never supplied follows a different path. The message gives the header name. A present but blank header instead faces its own constraints. Filters can also write responses before this advice runs.

## What to check

Compare a missing Idempotency-Key with a valid header and a zero amount. Keep the other fields valid and the user authenticated. Read [the handler tests](../../../backend/src/test/java/com/example/wallet/config/web/GlobalExceptionHandlerTest.java) to see which unexpected exception details stay out of the response.

---

Previous · [Jakarta Bean Validation](bean-validation.md) · Next · [Aspect-oriented programming with Spring AOP](spring-aop.md)
