import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { AuthService } from '../auth/auth.service';
import { authInterceptor } from './auth.interceptor';

const session = {
  user: { id: 'u-1', email: 'alice@example.com', fullName: 'Alice' },
  walletId: 'w-1',
};

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let auth: AuthService;

  beforeEach(() => {
    localStorage.clear();
    localStorage.setItem('digital_wallet_session_v3', JSON.stringify(session));
    TestBed.configureTestingModule({
      providers: [
        // logout() navigates to /auth/login; register it so navigation resolves.
        provideRouter([{ path: 'auth/login', children: [] }]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
  });

  async function refreshRequest(): Promise<TestRequest> {
    return vi.waitFor(() => backend.expectOne('/api/v1/auth/refresh'));
  }

  async function signIn(): Promise<void> {
    auth.login('alice@example.com', 'secret-password').subscribe();
    backend.expectOne('/api/v1/auth/login').flush({ ...session, accessToken: 'access-1' });
  }

  it('gets a token first after a page reload', async () => {
    http.get('/api/v1/wallets/me').subscribe();
    http.get('/api/v1/transactions').subscribe();

    (await refreshRequest()).flush({ accessToken: 'access-2' });
    const req = await vi.waitFor(() => backend.expectOne('/api/v1/wallets/me'));
    expect(req.request.headers.get('Authorization')).toBe('Bearer access-2');
    req.flush({});
    backend.expectOne('/api/v1/transactions').flush({});
  });

  it('uses the token another call got in the meantime', async () => {
    await signIn();
    http.get('/api/v1/wallets/me').subscribe();
    const slow = backend.expectOne('/api/v1/wallets/me');
    auth.refresh().subscribe();
    (await refreshRequest()).flush({ accessToken: 'access-2' });
    await vi.waitFor(() => expect(auth.accessToken()).toBe('access-2'));

    slow.flush(null, { status: 401, statusText: 'Unauthorized' });
    const retry = backend.expectOne('/api/v1/wallets/me');
    expect(retry.request.headers.get('Authorization')).toBe('Bearer access-2');
    retry.flush({});
  });

  afterEach(() => {
    backend.verify();
    localStorage.clear();
  });

  it('adds the bearer token to API calls', async () => {
    await signIn();
    http.get('/api/v1/wallets/me').subscribe();

    const req = backend.expectOne('/api/v1/wallets/me');
    expect(req.request.headers.get('Authorization')).toBe('Bearer access-1');
    req.flush({});
  });

  it('does not add the bearer token to auth endpoints', () => {
    http.post('/api/v1/auth/login', {}).subscribe();

    const req = backend.expectOne('/api/v1/auth/login');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('refreshes once on 401 and retries the original request with the new token', async () => {
    await signIn();
    let body: unknown;
    http.get('/api/v1/wallets/me').subscribe((res) => (body = res));

    backend
      .expectOne('/api/v1/wallets/me')
      .flush(null, { status: 401, statusText: 'Unauthorized' });
    (await refreshRequest()).flush({
      accessToken: 'access-2',
      tokenType: 'Bearer',
      expiresIn: 900,
    });

    const retry = await vi.waitFor(() => backend.expectOne('/api/v1/wallets/me'));
    expect(retry.request.headers.get('Authorization')).toBe('Bearer access-2');
    retry.flush({ ok: true });
    expect(body).toEqual({ ok: true });
  });

  it('uses a single refresh call for parallel 401 responses', async () => {
    await signIn();
    const bodies: unknown[] = [];
    http.get('/api/v1/wallets/me').subscribe((body) => bodies.push(body));
    http.get('/api/v1/transactions').subscribe((body) => bodies.push(body));

    backend
      .expectOne('/api/v1/wallets/me')
      .flush(null, { status: 401, statusText: 'Unauthorized' });
    backend
      .expectOne('/api/v1/transactions')
      .flush(null, { status: 401, statusText: 'Unauthorized' });

    // expectOne also fails when there are two.
    (await refreshRequest()).flush({
      accessToken: 'access-2',
      tokenType: 'Bearer',
      expiresIn: 900,
    });

    (await vi.waitFor(() => backend.expectOne('/api/v1/wallets/me'))).flush({ id: 1 });
    backend.expectOne('/api/v1/transactions').flush({ id: 2 });
    expect(bodies).toEqual([{ id: 1 }, { id: 2 }]);
  });

  it('logs out when the refresh fails', async () => {
    await signIn();
    let failed = false;
    http.get('/api/v1/wallets/me').subscribe({ error: () => (failed = true) });

    backend
      .expectOne('/api/v1/wallets/me')
      .flush(null, { status: 401, statusText: 'Unauthorized' });
    (await refreshRequest()).flush(null, { status: 401, statusText: 'Unauthorized' });
    // logout() still tries to revoke the (already invalid) refresh token server-side.
    (await vi.waitFor(() => backend.expectOne('/api/v1/auth/logout'))).flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    await vi.waitFor(() => expect(failed).toBe(true));
    expect(auth.isAuthenticated()).toBe(false);
  });
});
