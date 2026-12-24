# Clean Architecture

**English** · [ภาษาไทย](../../th/concepts/clean-architecture.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Architecture

## How does a click become a payment?

The confirmation screen knows which payment Mali approved. It should not need to know how an HTTP endpoint encodes an optional one-time code. The project puts that boundary behind a repository contract.

```mermaid
flowchart TD
    N0["Transfer screen"] --> N1["TransferFacade"] --> N2["SendTransferUseCase"] --> N3["TransferRepository"]
    N3 --> N4["TransferRepositoryImpl"] --> N5["WalletApiService"]
```

## How the wallet implements it

[send-transfer.use-case.ts · L9–28](../../../frontend/src/app/domain/usecases/transfer/send-transfer.use-case.ts#L9-L28)

```typescript
export class SendTransferUseCase {
  constructor(private readonly repository: TransferRepository) {}

  execute(request: {
    recipient: RecipientInput;
    amount: number;
    note: string | null;
    idempotencyKey: string;
    otp?: string;
    otpChallengeId?: string | null;
  }): Observable<Either<FailureEntity, TransferResultEntity>> {
    return this.repository.transfer(
      request.recipient,
      request.amount,
      request.note,
      request.idempotencyKey,
      request.otp,
      request.otpChallengeId,
    );
  }
```

Read the constructor first. The use case accepts a repository and forwards the payment details. Its result is an Observable carrying either a failure or a transfer result. This thin layer names the operation without tying it to Angular.

[transfer.repository.impl.ts · L42–48](../../../frontend/src/app/data/repositories/transfer.repository.impl.ts#L42-L48)

```typescript
  // Without a code the call is sent with four arguments, exactly as before the code step.
  return this.api
    .transfer(
      ...withoutTrailingUndefined(recipient, amount, note, idempotencyKey, otp, otpChallengeId),
    )
    .pipe(toEither(toTransferResultEntity));
}
```

The implementation strips unused trailing arguments before calling the HTTP service. The mapper converts the API result into a domain entity. The facade then uses `foldOrThrow()` so the screen can handle success and failure through its subscription.

## What to check

Trace the idempotency key through both excerpts. Dropping it in the adapter would change retry behavior even if the confirmation form stayed identical.

---

[Start with the payment story](../concepts.md) · Next · [Dependency injection](dependency-injection.md)
