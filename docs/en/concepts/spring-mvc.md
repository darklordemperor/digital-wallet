# Spring MVC request mapping

**English** · [ภาษาไทย](../../th/concepts/spring-mvc.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Requests and errors

## How does a transfer request turn into a Java call?

MVC routes an HTTP request to a controller method. Different parts of a transfer come from different places. The signed-in user supplies identity through authentication, a header identifies retries and the body describes the payment.

```mermaid
flowchart TD
    N0["Authenticated principal"] --> N1["Controller arguments"]
    N2["Idempotency header"] --> N1
    N3["Validated JSON"] --> N1 --> N4["Transfer use case"] --> N5["Created response"]
```

## How the wallet implements it

[TransferController.java · L62–73](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L62-L73)

```java
@PostMapping
@ResponseStatus(HttpStatus.CREATED)
@Operation(summary = "Transfer funds by PromptPay phone, bank account (recipient) or email (recipientEmail)")
public TransferResponse transfer(
        @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
        @Parameter(description = "Unique key to ensure idempotent transfer", required = true)
                @RequestHeader("Idempotency-Key")
                @NotBlank
                @Size(max = 128)
                String idempotencyKey,
        @Valid @RequestBody TransferRequest request) {
    String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
```

The class mapping supplies `/api/v1/transfers`. `@PostMapping` selects POST and `@ResponseStatus` declares 201 for a successful return. Spring resolves the principal from authentication and reads the required header separately from the request body.

[TransferController.java · L80–90](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L80-L90)

```java
TransferResult result = transferUseCase.execute(
        authenticatedUser.userId(),
        idempotencyKey,
        recipient,
        request.amount(),
        request.note(),
        requestId,
        request.otp(),
        request.otpChallengeId(),
        true);
return new TransferResponse(
```

The controller forwards the authenticated user ID, the normalized recipient, the amount and the request ID. It sets userInitiated to true and maps the result to a response record. A caller cannot select a different sender through a field in this body.

## What to check

Follow [`TransferIntegrationTest`](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java) from the POST request to the ledger assertions. Compare the retry key with the request ID. The former identifies the operation across attempts while the latter identifies a request.

---

Previous · [Security filter ordering](security-filter-chain.md) · Next · [Jakarta Bean Validation](bean-validation.md)
