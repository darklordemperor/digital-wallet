import {
  HttpClient,
  HttpContext,
  HttpErrorResponse,
  HttpHeaders,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import {
  MAX_RETRIES,
  NO_RETRY,
  REQUEST_TIMEOUT_MS,
  isTimeout,
  resilienceInterceptor,
  retryDelayMs,
} from './resilience.interceptor';

describe('resilienceInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([resilienceInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    backend.verify();
    vi.useRealTimers();
  });

  function postTransfer(withKey: boolean) {
    const result: { value?: unknown; error?: unknown } = {};
    const headers = withKey ? new HttpHeaders({ 'Idempotency-Key': 'tx-1' }) : new HttpHeaders();
    http
      .post('/api/v1/transfers', { amount: 10 }, { headers })
      .subscribe({ next: (v) => (result.value = v), error: (e) => (result.error = e) });
    return result;
  }

  it('retries an idempotent money POST after a dropped connection, with the same key', () => {
    const result = postTransfer(true);

    backend.expectOne('/api/v1/transfers').error(new ProgressEvent('error'), { status: 0 });
    vi.advanceTimersByTime(600);
    const retried = backend.expectOne('/api/v1/transfers');
    expect(retried.request.headers.get('Idempotency-Key')).toBe('tx-1');
    retried.flush({ transferId: 't-1' });

    expect(result.value).toEqual({ transferId: 't-1' });
  });

  it('never retries a POST without an Idempotency-Key', () => {
    const result = postTransfer(false);

    backend.expectOne('/api/v1/transfers').error(new ProgressEvent('error'), { status: 0 });
    vi.advanceTimersByTime(5000);

    backend.expectNone('/api/v1/transfers');
    expect(result.error).toBeInstanceOf(HttpErrorResponse);
  });

  it('honours a short Retry-After on 503 but leaves long back-offs to the user', () => {
    const quick = postTransfer(true);
    backend
      .expectOne('/api/v1/transfers')
      .flush(
        { code: 'DATABASE_BUSY' },
        { status: 503, statusText: 'Busy', headers: { 'Retry-After': '1' } },
      );
    vi.advanceTimersByTime(999);
    backend.expectNone('/api/v1/transfers');
    vi.advanceTimersByTime(1);
    backend.expectOne('/api/v1/transfers').flush({ ok: true });
    expect(quick.value).toEqual({ ok: true });

    const slow = postTransfer(true);
    backend
      .expectOne('/api/v1/transfers')
      .flush({}, { status: 503, statusText: 'Down', headers: { 'Retry-After': '60' } });
    vi.advanceTimersByTime(10_000);
    backend.expectNone('/api/v1/transfers');
    expect(slow.error).toBeInstanceOf(HttpErrorResponse);
  });

  it('does not retry a 500 (outcome unknown, worth a look)', () => {
    const result = postTransfer(true);
    backend.expectOne('/api/v1/transfers').flush({}, { status: 500, statusText: 'Error' });
    vi.advanceTimersByTime(5000);
    backend.expectNone('/api/v1/transfers');
    expect((result.error as HttpErrorResponse).status).toBe(500);
  });

  it('times out a hanging GET, retries it, then reports a timeout', () => {
    let error: unknown;
    http
      .get('/api/v1/wallets/me', { context: new HttpContext().set(REQUEST_TIMEOUT_MS, 1000) })
      .subscribe({ error: (e) => (error = e) });

    for (let attempt = 0; attempt <= MAX_RETRIES; attempt++) {
      // Each attempt hangs; after the timeout (and back-off) the next attempt is sent.
      backend.expectOne('/api/v1/wallets/me');
      vi.advanceTimersByTime(1000);
      vi.advanceTimersByTime(2000);
    }

    expect(isTimeout(error)).toBe(true);
  });

  it('respects NO_RETRY', () => {
    let error: unknown;
    http
      .get('/api/v1/wallets/me', { context: new HttpContext().set(NO_RETRY, true) })
      .subscribe({ error: (e) => (error = e) });
    backend.expectOne('/api/v1/wallets/me').flush({}, { status: 502, statusText: 'Bad Gateway' });
    vi.advanceTimersByTime(5000);
    backend.expectNone('/api/v1/wallets/me');
    expect(error).toBeInstanceOf(HttpErrorResponse);
  });
});

describe('retryDelayMs', () => {
  it('backs off exponentially for transient network and gateway errors only', () => {
    const delay1 = retryDelayMs(new HttpErrorResponse({ status: 0 }), 1)!;
    const delay2 = retryDelayMs(new HttpErrorResponse({ status: 504 }), 2)!;
    expect(delay1).toBeGreaterThanOrEqual(400);
    expect(delay1).toBeLessThan(500);
    expect(delay2).toBeGreaterThanOrEqual(800);
    expect(retryDelayMs(new HttpErrorResponse({ status: 422 }), 1)).toBeNull();
    expect(retryDelayMs(new HttpErrorResponse({ status: 503 }), 1)).toBeNull();
    expect(retryDelayMs(new Error('x'), 1)).toBeNull();
  });
});
