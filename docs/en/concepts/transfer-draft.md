# In-memory transfer drafts

**English** · [ภาษาไทย](../../th/concepts/transfer-draft.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Forms and component communication

## Does a pending payment survive a page change or a browser refresh?

The transfer component can disappear while a customer checks the mock mailbox. A root-provided service keeps the pending instruction in memory across those route changes. Reloading the document starts a new Angular application and loses that in-memory copy.

```mermaid
flowchart TD
    N0["Confirm payment"] --> N1["Save in memory"] --> N2["Visit mailbox"] --> N3["Return to transfer"]
    N3 --> N4["Within five minutes"] --> N5["Restore draft"]
    N3 --> N6["Expired"] --> N7["Discard draft"]
    N8["Logout"] --> N9["Clear draft"]
```

## How the wallet implements it

[transfer-session.service.ts · L23–41](../../../frontend/src/app/features/transfer/data-access/transfer-session.service.ts#L23-L41)

```typescript
const PENDING_TTL_MS = 5 * 60 * 1000;

@Injectable({ providedIn: 'root' })
export class TransferSessionService {
  private pending: PendingTransfer | null = null;
  private savedAt = 0;

  constructor() {
    // Cleared on logout without core importing this feature.
    inject(SessionCleanupService).register(() => this.clear());
  }

  save(state: PendingTransfer): void {
    this.pending = {
      ...state,
      recipient: { ...state.recipient },
    };
    this.savedAt = Date.now();
  }
```

The service remembers a draft and its save time. It copies the recipient object and registers a cleanup callback with the session service. This lets core sign-out logic clear feature data without importing the transfer feature.

[transfer-session.service.ts · L43–52](../../../frontend/src/app/features/transfer/data-access/transfer-session.service.ts#L43-L52)

```typescript
get(): PendingTransfer | null {
  if (!this.pending) {
    return null;
  }
  if (Date.now() - this.savedAt > PENDING_TTL_MS) {
    this.pending = null;
    return null;
  }
  return this.pending;
}
```

The getter checks the age when a caller requests the draft. The five-minute limit is enforced on access. The server’s approval challenge has a separate lifetime and remains authoritative.

## What to check

Follow [the logout cleanup](../../../frontend/src/app/core/auth/auth.service.ts#L146-L152). Compare returning through Angular navigation with [switching to another language build](language-switching.md), which loads a new document.

---

Previous · [Form changes and silent restoration](form-events.md) · Next · [Signal inputs, outputs and two-way binding](component-bindings.md)
