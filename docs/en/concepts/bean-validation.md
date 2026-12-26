# Jakarta Bean Validation

**English** · [ภาษาไทย](../../th/concepts/bean-validation.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Requests and errors

## Can a transfer specify two different recipients?

A sender can identify a recipient using a structured reference or an email. Before the transfer starts, the wallet checks field formats and a rule that depends on both fields together.

```mermaid
flowchart TD
    N0["Read request body"] --> N1["Validate amount and nested fields"] --> N2["Exactly one recipient"]
    N2 --> N3["Yes and fields valid"] --> N4["Normalize recipient"]
    N2 --> N5["No"] --> N6["Validation error"]
    N1 --> N7["Invalid field"] --> N6
```

## How the wallet implements it

[TransferController.java · L130–138](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L130-L138)

```java
public record TransferRequest(
        @Valid RecipientInput recipient,

        @Email @Size(max = 255) String recipientEmail,

        @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2)
        BigDecimal amount,

        @Size(max = 255) String note,
```

The controller applies `@Valid` to the body. The inner `@Valid` cascades to a supplied recipient. The amount is required, has a minimum of 0.01 and allows at most 17 integer and two fractional digits. The optional note has a separate length limit.

[TransferController.java · L146–150](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L146-L150)

```java
@AssertTrue(message = "give either recipient or recipientEmail")
public boolean isExactlyOneRecipient() {
    boolean hasEmail = recipientEmail != null && !recipientEmail.isBlank();
    return (recipient != null) != hasEmail;
}
```

The boolean property compares two presence checks. With both supplied or both absent, the two values are equal and the rule fails. A nonblank email still needs to satisfy the separate email constraint.

## What to check

Try the four combinations on paper using a valid email and a valid reference. Only the two single-recipient cases pass this rule. A syntactically valid request can still fail a balance check inside the [transaction](transactions.md).

---

Previous · [Spring MVC request mapping](spring-mvc.md) · Next · [Controller advice and exception handling](exception-handling.md)
