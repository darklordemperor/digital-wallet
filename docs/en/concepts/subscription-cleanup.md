# Subscription cleanup with takeUntilDestroyed

**English** · [ภาษาไทย](../../th/concepts/subscription-cleanup.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · RxJS and reactive state

## What happens to a delayed result after the customer leaves a page?

A stream of user edits can outlive the work it started. The autocomplete and transfer screens attach subscriptions to their Angular lifetime. The transfer screen also checks that a result still belongs to the current challenge.

```mermaid
flowchart TD
    N0["Component created"] --> N1["Subscribe"]
    N1 --> N2["Value arrives"] --> N3["Check current reference"] --> N4["Use matching result"]
    N1 --> N5["Component destroyed"] --> N6["End subscription"]
```

## How the wallet implements it

[recipient-autocomplete.component.ts · L154–160](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L154-L160)

```typescript
constructor() {
  // New results: reset the highlight and show the list again.
  this.query.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
    this.active.set(-1);
    this.dismissed.set(false);
  });
}
```

Each edit resets the highlighted item and dismissal flag. The constructor runs in an injection context, so takeUntilDestroyed can obtain the lifetime directly. When Angular destroys the component, this subscription ends.

[transfer-otp-state.ts · L117–127](../../../frontend/src/app/features/transfer/data-access/transfer-otp-state.ts#L117-L127)

```typescript
  if (!reference) {
    return;
  }
  waitForEmail(this.data, reference)
    .pipe(takeUntilDestroyed(this.destroyRef))
    .subscribe((mail) => {
      if (this.info()?.reference === reference) {
        use(mail);
      }
    });
}
```

The transfer method passes an explicit DestroyRef. Leaving the page stops listening. Requesting another code while staying on the page is different. The reference comparison prevents a previous email from being used for the current challenge.

## What to check

Compare cleanup on destruction with [switchMap cancellation](rxjs.md). One follows a component’s lifetime. The other switches between requests while that component is still active.

---

Previous · [Converting Observables to Signals](rxjs-interop.md) · Next · [Bounded polling with RxJS](rxjs-polling.md)
