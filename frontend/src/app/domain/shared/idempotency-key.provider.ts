/**
 * Port for client-generated Idempotency-Keys (`<prefix>-<uuid>`): generated once per money request, reused
 * on its retries, renewed when the request changes. Bound to an implementation in injection.ts.
 */
export abstract class IdempotencyKeyProvider {
  abstract next(prefix: string): string;
}
