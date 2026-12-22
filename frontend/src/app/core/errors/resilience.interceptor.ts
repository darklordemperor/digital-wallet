import {
  HttpContextToken,
  HttpErrorResponse,
  HttpHeaders,
  HttpInterceptorFn,
  HttpRequest,
} from '@angular/common/http';
import { TimeoutError, catchError, retry, throwError, timeout, timer } from 'rxjs';
import { parseRetryAfter } from './http-error';

/** Per-request timeout in ms (default 15 s). Downloads raise it; 0 disables it. */
export const REQUEST_TIMEOUT_MS = new HttpContextToken<number>(() => 15_000);
/** Opt a request out of automatic retries. */
export const NO_RETRY = new HttpContextToken<boolean>(() => false);

export const MAX_RETRIES = 2;
const BASE_DELAY_MS = 400;
/** Longer server back-off requests are not retried automatically; the user decides. */
const MAX_RETRY_AFTER_SECONDS = 5;
export const TIMEOUT_STATUS_TEXT = 'Request Timeout';

/** True for a request that the client gave up on (as opposed to one that could not connect). */
export function isTimeout(err: unknown): boolean {
  return (
    err instanceof HttpErrorResponse && err.status === 0 && err.statusText === TIMEOUT_STATUS_TEXT
  );
}

/**
 * Timeout + automatic retry for requests that are safe to send twice:
 * reads (GET/HEAD), and writes carrying an `Idempotency-Key` (top-ups, transfers, reversals), because the backend
 * replays the original result for a repeated key instead of moving money again. Only transient failures are retried:
 * no connection / timeout (status 0), 502, 504 and 503 with a short `Retry-After` (DATABASE_BUSY,
 * SERVICE_UNAVAILABLE). A 500 is never retried: the outcome is unknown and should be looked at.
 *
 * Registered innermost, so each attempt carries the current access token and the outer interceptors see only the
 * final outcome.
 */
export const resilienceInterceptor: HttpInterceptorFn = (req, next) => {
  const timeoutMs = req.context.get(REQUEST_TIMEOUT_MS);
  const retryable = !req.context.get(NO_RETRY) && isSafeToRepeat(req);

  let attempt$ = next(req);
  if (timeoutMs > 0) {
    attempt$ = attempt$.pipe(
      // each, not first: HttpClient emits a Sent event immediately, which would satisfy a first-value timeout.
      // each also restarts on every progress event, so a slow but moving download is not cut off.
      timeout({ each: timeoutMs }),
      catchError((err: unknown) =>
        throwError(() =>
          err instanceof TimeoutError
            ? new HttpErrorResponse({
                status: 0,
                statusText: TIMEOUT_STATUS_TEXT,
                url: req.urlWithParams,
                headers: new HttpHeaders(),
              })
            : err,
        ),
      ),
    );
  }
  if (!retryable) {
    return attempt$;
  }
  return attempt$.pipe(
    retry({
      count: MAX_RETRIES,
      delay: (err: unknown, retryCount: number) => {
        const delayMs = retryDelayMs(err, retryCount);
        return delayMs === null ? throwError(() => err) : timer(delayMs);
      },
    }),
  );
};

export function isSafeToRepeat(req: HttpRequest<unknown>): boolean {
  return req.method === 'GET' || req.method === 'HEAD' || req.headers.has('Idempotency-Key');
}

/** Milliseconds to wait before retry number {@code retryCount} (1-based), or null when not retryable. */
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
