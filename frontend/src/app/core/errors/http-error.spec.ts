import { HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { FailureEntity } from '../../domain/shared/failure.entity';
import {
  describeHttpError,
  isHandledGlobally,
  isOutcomeUnknown,
  parseRetryAfter,
  problemOf,
} from './http-error';

function httpError(status: number, body: unknown, headers: Record<string, string> = {}) {
  return new HttpErrorResponse({ status, error: body, headers: new HttpHeaders(headers) });
}

describe('describeHttpError', () => {
  it('reads code, detail, requestId, field errors and Retry-After from a ProblemDetail', () => {
    const info = describeHttpError(
      httpError(
        400,
        {
          code: 'VALIDATION_ERROR',
          detail: 'One or more fields are invalid.',
          requestId: 'r-1',
          errors: { amount: 'must be greater than 0' },
        },
        { 'Retry-After': '5' },
      ),
      'fallback',
    );

    expect(info).toEqual({
      status: 400,
      code: 'VALIDATION_ERROR',
      message: 'One or more fields are invalid.',
      requestId: 'r-1',
      retryAfterSeconds: 5,
      fieldErrors: { amount: 'must be greater than 0' },
    });
  });

  it('prefers the catalog message for known codes and falls back to detail, then the default', () => {
    expect(describeHttpError(httpError(500, { code: 'INTERNAL_ERROR' }), 'x').message).toContain(
      'Something went wrong on our side',
    );
    expect(
      describeHttpError(httpError(422, { code: 'SOME_NEW_CODE', detail: 'Server text' }), 'x')
        .message,
    ).toBe('Server text');
    expect(describeHttpError(httpError(502, '<html>bad gateway</html>'), 'Default').message).toBe(
      'Default',
    );
    expect(describeHttpError(new Error('boom'), 'Default').message).toBe('Default');
  });

  it('explains status 0 as a connection problem', () => {
    expect(describeHttpError(httpError(0, null), 'x').message).toContain('Cannot reach the server');
  });
});

describe('isHandledGlobally', () => {
  it('covers offline, 429, 5xx and FORBIDDEN only', () => {
    expect(isHandledGlobally(httpError(0, null))).toBe(true);
    expect(isHandledGlobally(httpError(429, {}))).toBe(true);
    expect(isHandledGlobally(httpError(503, {}))).toBe(true);
    expect(isHandledGlobally(httpError(403, { code: 'FORBIDDEN' }))).toBe(true);
    expect(isHandledGlobally(httpError(403, { code: 'MFA_REQUIRED' }))).toBe(false);
    expect(isHandledGlobally(httpError(422, { code: 'INSUFFICIENT_BALANCE' }))).toBe(false);
    expect(isHandledGlobally(new Error('x'))).toBe(false);
  });
});

describe('parseRetryAfter', () => {
  it('accepts delta seconds and HTTP dates', () => {
    expect(parseRetryAfter('30')).toBe(30);
    expect(parseRetryAfter(null)).toBeNull();
    expect(parseRetryAfter('soon')).toBeNull();
    const inTenSeconds = new Date(Date.now() + 10_000).toUTCString();
    expect(parseRetryAfter(inTenSeconds)).toBeGreaterThanOrEqual(9);
  });
});

describe('problemOf', () => {
  it('returns the ProblemDetail body of an HTTP error', () => {
    const problem = problemOf(
      httpError(422, { code: 'DAILY_LIMIT_EXCEEDED', detail: 'Limit reached' }),
    );
    expect(problem?.code).toBe('DAILY_LIMIT_EXCEEDED');
    expect(problem?.detail).toBe('Limit reached');
  });

  it('returns null for a body that is not a problem, or for a non-HTTP error', () => {
    expect(problemOf(httpError(502, '<html>Bad Gateway</html>'))).toBeNull();
    expect(problemOf(httpError(500, { message: 'no code or detail' }))).toBeNull();
    expect(problemOf(new Error('boom'))).toBeNull();
    expect(problemOf(undefined)).toBeNull();
  });
});

describe('error helpers with a domain FailureEntity', () => {
  const failure = new FailureEntity({
    status: 422,
    code: 'WALLET_FROZEN',
    message: 'Your wallet is frozen.',
    detail: 'Wallet w-1 is frozen',
    requestId: 'req-9',
    outcomeUnknown: false,
    handledGlobally: false,
  });

  it('describe, problemOf, isHandledGlobally and isOutcomeUnknown read the failure', () => {
    expect(describeHttpError(failure, 'fallback').message).toBe('Your wallet is frozen.');
    expect(describeHttpError(new FailureEntity({ status: 500 }), 'fallback').message).toBe(
      'fallback',
    );
    expect(problemOf(failure)).toEqual({
      status: 422,
      code: 'WALLET_FROZEN',
      detail: 'Wallet w-1 is frozen',
      requestId: 'req-9',
    });
    expect(problemOf(new FailureEntity({ status: 0 }))).toBeNull();
    expect(isHandledGlobally(new FailureEntity({ status: 0, handledGlobally: true }))).toBe(true);
    expect(isOutcomeUnknown(new FailureEntity({ status: 504, outcomeUnknown: true }))).toBe(true);
    expect(isOutcomeUnknown(failure)).toBe(false);
  });
});
