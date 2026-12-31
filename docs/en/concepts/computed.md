# Computed Signals

**English** · [ภาษาไทย](../../th/concepts/computed.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Angular

## Why does the transfer form show only bank recipients?

The saved list may contain several recipient types. The screen needs a bank-only view. Maintaining a second writable list would require synchronizing it after every load or edit.

```mermaid
flowchart TD
    N0["Saved recipients"] --> N1["Read saved signal"] --> N2["Filter BANK_ACCOUNT"] --> N3["Bank recipients"]
    N4["Saved list changes"] --> N5["Recompute on next read"] --> N3
```

## How the wallet implements it

[transfer-form.component.ts · L146–148](../../../frontend/src/app/features/transfer/ui/transfer-form.component.ts#L146-L148)

```typescript
protected readonly savedBankRecipients = computed(() =>
  this.saved().filter((s) => s.type === 'BANK_ACCOUNT'),
);
```

The callback reads `saved()`, so Angular tracks that signal as a dependency. On the next read after a change, the filter runs again. Subsequent reads reuse the result until a dependency changes.

[transfer.component.ts · L174–180](../../../frontend/src/app/features/transfer/transfer.component.ts#L174-L180)

```typescript
protected readonly lookingUp = signal(false);
protected readonly submitting = signal(false);
protected readonly errorMessage = signal<string | null>(null);
/** The last attempt may or may not have moved money (connection lost). Re-sending the same key settles it. */
protected readonly outcomeUnknown = signal(false);
protected readonly saveRecipient = signal(false);
protected readonly nickname = signal('');
```

A submission flag or nickname edit does not appear in the computed expression. Updating one of these values alone does not invalidate the bank list. The saved list remains the authoritative input.

## What to check

Search the component for `savedBankRecipients` and `saved.set`. If a future filter should respond to a search term, the computed expression must read that term as a signal too.

---

Previous · [Angular Signals](signals.md) · Next · [NgRx Store and reducers](ngrx-store.md)
