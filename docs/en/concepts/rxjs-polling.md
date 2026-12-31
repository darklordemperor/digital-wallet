# Bounded polling with RxJS

**English** · [ภาษาไทย](../../th/concepts/rxjs-polling.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · RxJS and reactive state

## Why might a new email code take a moment to appear?

A payment approval request and its mock email arrive through separate operations. The wallet asks the mailbox for the matching reference several times. It stops as soon as a match arrives or the attempt budget runs out.

```mermaid
flowchart TD
    N0["Start"] --> N1["Request latest five messages"] --> N2["Look for reference"]
    N2 --> N3["Found"] --> N4["Emit once and complete"]
    N2 --> N5["Missing or failed"] --> N6["Attempts remain"]
    N6 --> N7["Wait then retry"] --> N1
    N6 --> N8["Budget exhausted"] --> N9["Complete without a value"]
```

## How the wallet implements it

[wait-for-email.ts · L4–5](../../../frontend/src/app/shared/mock-email/wait-for-email.ts#L4-L5)

```typescript
const POLL_INTERVAL_MS = 500;
const MAX_POLLS = 40;
```

The interval is half a second and the limit is forty subscriptions. That gives roughly twenty seconds of pauses with fast responses. Individual network calls add time, so this is not a strict wall-clock deadline.

[wait-for-email.ts · L11–23](../../../frontend/src/app/shared/mock-email/wait-for-email.ts#L11-L23)

```typescript
export function waitForEmail(
  mailbox: { mockMailbox(limit?: number): Observable<readonly MockEmailEntity[]> },
  reference: string,
): Observable<MockEmailEntity> {
  return defer(() => mailbox.mockMailbox(5)).pipe(
    // A failed attempt counts as "not there yet".
    catchError(() => of([] as readonly MockEmailEntity[])),
    map((mails) => mails.find((mail) => mail.subject.includes(reference))),
    repeat({ count: MAX_POLLS, delay: POLL_INTERVAL_MS }),
    filter((mail) => mail !== undefined),
    take(1),
  );
}
```

Defer starts a fresh mailbox call for each attempt. A failed call yields an empty list. Repeat schedules another attempt after completion. The filter drops misses and take(1) ends the sequence on the first match.

## What to check

The mailbox call examines only the latest five messages. An older matching email can be outside that window. Read [the transfer caller](../../../frontend/src/app/features/transfer/data-access/transfer-otp-state.ts#L117-L127) for its reference and component-lifetime checks.

---

Previous · [Subscription cleanup with takeUntilDestroyed](subscription-cleanup.md) · Next · [RxJS marble tests and virtual time](marble-tests.md)
