# Form changes and silent restoration

**English** · [ภาษาไทย](../../th/concepts/form-events.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Forms and component communication

## Why should editing an amount create a new payment key, while returning from the mailbox keeps the old one?

Mali can leave the transfer page to read a mock email. Restoring her existing instruction should preserve its identity. Editing an amount or note changes the instruction and calls for a fresh key.

```mermaid
flowchart TD
    N0["User edit"] --> N1["Form emits change"] --> N2["Renew payment key"]
    N3["Return from mailbox"] --> N4["Patch without emission"] --> N5["Restore previous key"]
```

## How the wallet implements it

[transfer.component.ts · L303–310](../../../frontend/src/app/features/transfer/transfer.component.ts#L303-L310)

```typescript
constructor() {
  this.renewIdempotencyKey();
  // A different amount or note is a different transfer: it needs a new key.
  this.form.valueChanges.subscribe(() => {
    this.renewIdempotencyKey();
    this.errorMessage.set(null);
  });
}
```

The constructor gives the form an initial key and listens to valueChanges. A change renews the key and clears the previous error. Programmatic writes normally participate in the same event stream as user changes.

[transfer.component.ts · L566–578](../../../frontend/src/app/features/transfer/transfer.component.ts#L566-L578)

```typescript
private restorePending(): void {
  const pending = this.transferSession.get();
  if (!pending) {
    return;
  }
  this.recipient.set(pending.recipient);
  this.form.patchValue({ amount: pending.amount, note: pending.note }, { emitEvent: false });
  this.preview.set(pending.preview);
  this.otpInfo.set(pending.otpInfo);
  this.otpRequired.set(pending.otpRequired);
  this.idempotencyKey.set(pending.idempotencyKey);
  this.saveRecipient.set(pending.saveRecipient);
  this.nickname.set(pending.nickname);
```

The restoration path patches amount and note with emitEvent set to false. The controls get their saved values without triggering the edit listener. The handler also restores the preview, OTP state and original key.

## What to check

Compare [the pending draft](transfer-draft.md) with [server idempotency](idempotency.md). A form event controls the client’s choice of key. The server still checks the payment details when a key is reused.

---

Previous · [Validation and submission state](form-validation.md) · Next · [In-memory transfer drafts](transfer-draft.md)
