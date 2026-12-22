import { HttpClient, HttpContext, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ConnectivityService } from './connectivity.service';
import { errorInterceptor } from './error.interceptor';
import { SILENT_ERRORS } from './http-error';
import { ToastService } from './toast.service';

describe('errorInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let toasts: ToastService;
  let connectivity: ConnectivityService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    toasts = TestBed.inject(ToastService);
    connectivity = TestBed.inject(ConnectivityService);
  });

  afterEach(() => backend.verify());

  function call(context?: HttpContext): { error: unknown } {
    const result: { error: unknown } = { error: undefined };
    http.get('/api/v1/wallets/me', { context }).subscribe({ error: (e) => (result.error = e) });
    return result;
  }

  it('shows a 5xx with its requestId and still re-throws', () => {
    const result = call();
    backend
      .expectOne('/api/v1/wallets/me')
      .flush(
        { code: 'INTERNAL_ERROR', detail: 'An unexpected error occurred.', requestId: 'req-42' },
        { status: 500, statusText: 'Server Error' },
      );

    expect(result.error).toBeTruthy();
    expect(toasts.toasts()).toHaveLength(1);
    expect(toasts.toasts()[0].requestId).toBe('req-42');
    expect(toasts.toasts()[0].message).toContain('Something went wrong on our side');
  });

  it('marks the app offline on status 0 and online again after a success', () => {
    call();
    backend.expectOne('/api/v1/wallets/me').error(new ProgressEvent('error'), { status: 0 });

    expect(connectivity.online()).toBe(false);
    expect(toasts.toasts()[0].message).toContain('Cannot reach the server');

    call();
    backend.expectOne('/api/v1/wallets/me').flush({});
    expect(connectivity.online()).toBe(true);
  });

  it('starts the rate-limit cool-down from Retry-After instead of a toast', () => {
    call();
    backend
      .expectOne('/api/v1/wallets/me')
      .flush(
        { code: 'RATE_LIMITED' },
        { status: 429, statusText: 'Too Many Requests', headers: { 'Retry-After': '17' } },
      );

    const until = toasts.rateLimitedUntil();
    expect(until).not.toBeNull();
    expect(Math.round((until! - Date.now()) / 1000)).toBe(17);
    expect(toasts.toasts()).toHaveLength(0);
  });

  it('leaves business errors (4xx with a code) to the component', () => {
    call();
    backend
      .expectOne('/api/v1/wallets/me')
      .flush(
        { code: 'INSUFFICIENT_BALANCE', detail: 'Insufficient balance.' },
        { status: 422, statusText: 'Unprocessable' },
      );

    expect(toasts.toasts()).toHaveLength(0);
  });

  it('reports 403 FORBIDDEN but not MFA step-up errors', () => {
    call();
    backend
      .expectOne('/api/v1/wallets/me')
      .flush({ code: 'MFA_REQUIRED' }, { status: 403, statusText: 'Forbidden' });
    expect(toasts.toasts()).toHaveLength(0);

    call();
    backend
      .expectOne('/api/v1/wallets/me')
      .flush({ code: 'FORBIDDEN' }, { status: 403, statusText: 'Forbidden' });
    expect(toasts.toasts()[0].message).toContain('do not have access');
  });

  it('stays quiet for requests marked SILENT_ERRORS', () => {
    call(new HttpContext().set(SILENT_ERRORS, true));
    backend.expectOne('/api/v1/wallets/me').flush({}, { status: 503, statusText: 'Unavailable' });

    expect(toasts.toasts()).toHaveLength(0);
  });
});
