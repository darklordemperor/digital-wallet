import { HttpContextToken, HttpErrorResponse } from '@angular/common/http';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { ProblemDetail } from '../models/wallet.models';
import { messageForCode } from './error-messages';

/** Set on a request whose failure must not raise a global toast (best-effort calls such as logout). */
export const SILENT_ERRORS = new HttpContextToken<boolean>(() => false);

/** Everything the UI needs from a failed call, parsed once from an RFC 9457 ProblemDetail. */
export interface HttpErrorInfo {
  /** HTTP status; 0 when the request never reached the server (offline, DNS, CORS, timeout). */
  status: number;
  code: string | null;
  message: string;
  requestId: string | null;
  /** From the `Retry-After` header (429, 423, 503), in seconds. */
  retryAfterSeconds: number | null;
  fieldErrors: Record<string, string>;
}

export function describeHttpError(err: unknown, fallback: string): HttpErrorInfo {
  if (err instanceof FailureEntity) {
    return {
      status: err.status,
      code: err.code,
      message: err.message ?? fallback,
      requestId: err.requestId,
      retryAfterSeconds: err.retryAfterSeconds,
      fieldErrors: { ...err.fieldErrors },
    };
  }
  if (!(err instanceof HttpErrorResponse)) {
    return {
      status: -1,
      code: null,
      message: fallback,
      requestId: null,
      retryAfterSeconds: null,
      fieldErrors: {},
    };
  }
  const body = isProblem(err.error) ? err.error : null;
  const code = body?.code ?? null;
  return {
    status: err.status,
    code,
    message: pickMessage(err.status, code, body?.detail, fallback) ?? fallback,
    requestId: body?.requestId ?? err.headers?.get('X-Request-Id') ?? null,
    retryAfterSeconds: parseRetryAfter(err.headers?.get('Retry-After') ?? null),
    fieldErrors: (body?.['errors'] as Record<string, string> | undefined) ?? {},
  };
}

/**
 * The RFC 9457 ProblemDetail body of a failed call, or null when `err` is not an HTTP error or carries no
 * problem body. For a component that needs the raw `code` / `detail` of a business error.
 */
export function problemOf(err: unknown): ProblemDetail | null {
  if (err instanceof FailureEntity) {
    return err.code === null && err.detail === null
      ? null
      : {
          status: err.status,
          code: (err.code ?? undefined) as ProblemDetail['code'],
          detail: err.detail ?? undefined,
          requestId: err.requestId ?? undefined,
        };
  }
  return err instanceof HttpErrorResponse && isProblem(err.error) ? err.error : null;
}

/**
 * Failures the error interceptor already reports app-wide (offline, rate limit, server errors, forbidden).
 * Components should not show a second message for these.
 */
export function isHandledGlobally(err: unknown): boolean {
  if (err instanceof FailureEntity) {
    return err.handledGlobally;
  }
  if (!(err instanceof HttpErrorResponse)) {
    return false;
  }
  const code = isProblem(err.error) ? err.error.code : undefined;
  return (
    err.status === 0 ||
    err.status === 429 ||
    err.status >= 500 ||
    (err.status === 403 && code === 'FORBIDDEN')
  );
}

/**
 * The request may or may not have been applied: the connection dropped or timed out, or a gateway gave up
 * waiting for the backend. For an idempotent money request the safe next step is to send it again with the
 * same Idempotency-Key: the server either replays the original result or applies it once.
 */
export function isOutcomeUnknown(err: unknown): boolean {
  if (err instanceof FailureEntity) {
    return err.outcomeUnknown;
  }
  return (
    err instanceof HttpErrorResponse &&
    (err.status === 0 || err.status === 502 || err.status === 504)
  );
}

/**
 * Data-layer step (AIS RepositoryImpl catch block): turns an HTTP error into the domain [FailureEntity],
 * computing once everything the error helpers above would derive from the raw response.
 */
export function toFailureEntity(err: HttpErrorResponse): FailureEntity {
  const body = isProblem(err.error) ? err.error : null;
  const code = body?.code ?? null;
  return new FailureEntity({
    status: err.status,
    code,
    message: pickMessage(err.status, code, body?.detail, null),
    detail: body?.detail ?? null,
    requestId: body?.requestId ?? err.headers?.get('X-Request-Id') ?? null,
    retryAfterSeconds: parseRetryAfter(err.headers?.get('Retry-After') ?? null),
    fieldErrors: (body?.['errors'] as Record<string, string> | undefined) ?? {},
    outcomeUnknown: isOutcomeUnknown(err),
    handledGlobally: isHandledGlobally(err),
  });
}

export function parseRetryAfter(value: string | null): number | null {
  if (!value) {
    return null;
  }
  const seconds = Number(value);
  if (Number.isFinite(seconds) && seconds >= 0) {
    return Math.ceil(seconds);
  }
  const date = Date.parse(value);
  return Number.isNaN(date) ? null : Math.max(0, Math.ceil((date - Date.now()) / 1000));
}

function pickMessage(
  status: number,
  code: string | null,
  detail: string | undefined,
  fallback: string | null,
): string | null {
  if (status === 0) {
    return 'Cannot reach the server. Check your connection and try again.';
  }
  // Validation details name the offending field, so they beat the generic text for the code.
  if (code === 'VALIDATION_ERROR' && detail) {
    return detail;
  }
  return messageForCode(code) ?? detail ?? fallback;
}

function isProblem(value: unknown): value is ProblemDetail & Record<string, unknown> {
  return typeof value === 'object' && value !== null && ('code' in value || 'detail' in value);
}
