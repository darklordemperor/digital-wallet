# HTTP timeouts and retry backoff

**English** · [ภาษาไทย](../../th/concepts/http-retries.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · API resilience

## When will Angular try a failed request again?

A timeout tells the browser that a reply was late. It cannot say whether a payment committed. The resilience interceptor first checks whether repeating the request is safe, then decides whether the error is temporary.

```mermaid
flowchart TD
    N0["HTTP failure"] --> N1["Safe to repeat"]
    N1 --> N2["No"] --> N3["Surface error"]
    N1 --> N4["Yes"] --> N5["Check status and retry budget"]
    N5 --> N6["Eligible"] --> N7["Delay then retry"]
    N5 --> N8["Ineligible"] --> N3
```

## How the wallet implements it

[resilience.interceptor.ts · L77–79](../../../frontend/src/app/core/errors/resilience.interceptor.ts#L77-L79)

```typescript
export function isSafeToRepeat(req: HttpRequest<unknown>): boolean {
  return req.method === 'GET' || req.method === 'HEAD' || req.headers.has('Idempotency-Key');
}
```

GET and HEAD qualify. A write needs an Idempotency-Key header. The interceptor also supports an explicit opt-out. The [default timeout and retry budget](../../../frontend/src/app/core/errors/resilience.interceptor.ts#L11-L19) are 15 seconds per attempt and up to two additional attempts.

[resilience.interceptor.ts · L82–98](../../../frontend/src/app/core/errors/resilience.interceptor.ts#L82-L98)

```typescript
export function retryDelayMs(err: unknown, retryCount: number): number | null {
  if (!(err instanceof HttpErrorResponse)) {
    return null;
  }
  if (err.status === 503) {
    const retryAfter = parseRetryAfter(err.headers?.get('Retry-After') ?? null);
    if (retryAfter === null || retryAfter > MAX_RETRY_AFTER_SECONDS) {
      return null;
    }
    return Math.max(retryAfter * 1000, BASE_DELAY_MS);
  }
  if (err.status === 0 || err.status === 502 || err.status === 504) {
    // Exponential back-off with jitter so many clients do not retry in lockstep.
    return BASE_DELAY_MS * 2 ** (retryCount - 1) + Math.floor(Math.random() * 100);
  }
  return null;
}
```

A 503 needs a usable Retry-After of at most five seconds. Status 0, 502 and 504 use increasing delays with a small random variation so clients spread out their retries. A 429 does not enter either branch.

## What to check

Compare the 503 and 429 paths. Both can include a delay header, but only one qualifies here. For an uncertain transfer result, see [the payment key](idempotency.md) and keep the original instruction together.

---

Previous · [Redis circuit breaker and fallback](circuit-breaker.md) · Next · [Problem Details and request IDs](problem-details.md)
