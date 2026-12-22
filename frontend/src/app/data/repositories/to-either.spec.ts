import { HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { firstValueFrom, of, throwError } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { toEither, withoutTrailingUndefined } from './to-either';

describe('toEither', () => {
  it('maps the DTO into a Right entity', async () => {
    const result = await firstValueFrom(
      of({ amount: '12.5' }).pipe(toEither((d) => Number(d.amount))),
    );
    expect(
      result.fold(
        () => null,
        (v) => v,
      ),
    ).toBe(12.5);
  });

  it('turns an HTTP error into a Left FailureEntity with everything the UI needs', async () => {
    const http = new HttpErrorResponse({
      status: 422,
      error: { code: 'DAILY_LIMIT_EXCEEDED', detail: 'Over the limit', requestId: 'req-1' },
      headers: new HttpHeaders({ 'Retry-After': '3' }),
    });
    const result = await firstValueFrom(throwError(() => http).pipe(toEither((d: unknown) => d)));
    const failure = result.fold(
      (f) => f,
      () => null,
    ) as FailureEntity;
    expect(failure).toBeInstanceOf(FailureEntity);
    expect(failure.status).toBe(422);
    expect(failure.code).toBe('DAILY_LIMIT_EXCEEDED');
    expect(failure.detail).toBe('Over the limit');
    expect(failure.requestId).toBe('req-1');
    expect(failure.retryAfterSeconds).toBe(3);
    expect(failure.outcomeUnknown).toBe(false);
    expect(failure.handledGlobally).toBe(false);
  });

  it('marks dropped connections as outcome unknown and server errors as handled globally', async () => {
    const offline = await firstValueFrom(
      throwError(() => new HttpErrorResponse({ status: 0 })).pipe(toEither((d: unknown) => d)),
    );
    const f0 = offline.fold(
      (f) => f,
      () => null,
    ) as FailureEntity;
    expect(f0.outcomeUnknown).toBe(true);
    expect(f0.handledGlobally).toBe(true);
    expect(f0.message).toBe('Cannot reach the server. Check your connection and try again.');

    const gateway = await firstValueFrom(
      throwError(() => new HttpErrorResponse({ status: 504, error: '<html>' })).pipe(
        toEither((d: unknown) => d),
      ),
    );
    const f504 = gateway.fold(
      (f) => f,
      () => null,
    ) as FailureEntity;
    expect(f504.outcomeUnknown).toBe(true);
    expect(f504.code).toBeNull();
    expect(f504.message).toBeNull();
  });

  it('re-throws a non-HTTP error (a programming mistake) instead of hiding it as a failure', async () => {
    const bug = new TypeError('mapper broke');
    await expect(
      firstValueFrom(throwError(() => bug).pipe(toEither((d: unknown) => d))),
    ).rejects.toBe(bug);
  });
});

describe('withoutTrailingUndefined', () => {
  it('drops only trailing undefined arguments', () => {
    expect(withoutTrailingUndefined('ma', '', undefined)).toEqual(['ma', '']);
    expect(withoutTrailingUndefined('r', 10, null, 'key', undefined, undefined)).toEqual([
      'r',
      10,
      null,
      'key',
    ]);
    expect(withoutTrailingUndefined('r', undefined, 'x')).toEqual(['r', undefined, 'x']);
    expect(withoutTrailingUndefined(undefined)).toEqual([]);
  });
});
