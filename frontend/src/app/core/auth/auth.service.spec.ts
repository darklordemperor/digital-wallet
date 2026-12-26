import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { vi } from 'vitest';
import { AuthResponse } from '../models/wallet.models';
import { SessionCleanupService } from '../session/session-cleanup.service';
import { AuthService } from './auth.service';

const STORAGE_KEY = 'digital_wallet_session_v3';

const loginResponse: AuthResponse = {
  accessToken: 'access-1',
  tokenType: 'Bearer',
  expiresIn: 900,
  user: { id: 'u-1', email: 'alice@example.com', fullName: 'Alice' },
  walletId: 'w-1',
};

describe('AuthService', () => {
  let service: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  /** Refreshing starts behind a lock, so the request is there a moment later. */
  async function refreshRequest(): Promise<TestRequest> {
    return vi.waitFor(() => http.expectOne('/api/v1/auth/refresh'));
  }

  function restart(): void {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  }

  function login(): void {
    service.login('alice@example.com', 'secret-password').subscribe();
    http.expectOne('/api/v1/auth/login').flush(loginResponse);
  }

  it('keeps the session after login, but the token only in memory', () => {
    login();

    expect(service.isAuthenticated()).toBe(true);
    expect(service.accessToken()).toBe('access-1');
    expect(localStorage.getItem(STORAGE_KEY)).toContain('alice@example.com');
    expect(JSON.stringify(localStorage)).not.toContain('access-1');

    restart();
    expect(service.isAuthenticated()).toBe(true);
    expect(service.accessToken()).toBeNull();
  });

  it.each(['digital_wallet_session_v1', 'digital_wallet_session_v2'])(
    'deletes %s, which an older version stored with a token',
    (old) => {
      localStorage.setItem(old, JSON.stringify(loginResponse));
      restart();

      expect(service.isAuthenticated()).toBe(false);
      expect(localStorage.getItem(old)).toBeNull();
    },
  );

  it('drops its token when another tab signs in as someone else', () => {
    login();
    const other = { user: { ...loginResponse.user, id: 'u-2' }, walletId: 'w-2' };
    localStorage.setItem(STORAGE_KEY, JSON.stringify(other));
    window.dispatchEvent(new StorageEvent('storage', { key: STORAGE_KEY }));

    expect(service.user()?.id).toBe('u-2');
    expect(service.accessToken()).toBeNull();
  });

  it('sends the CSRF token the server set with the refresh cookie', async () => {
    login();
    document.cookie = 'XSRF-TOKEN=csrf-1; path=/';

    service.refresh().subscribe();

    const req = await refreshRequest();
    expect(req.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-1');
    req.flush({ accessToken: 'access-2', tokenType: 'Bearer', expiresIn: 900 });
    document.cookie = 'XSRF-TOKEN=; path=/; max-age=0';
  });

  it('tells the server how long the user has been idle, and renews an old token once', async () => {
    login();
    service.renewIfOlderThan(60_000);
    expect(http.match('/api/v1/auth/refresh')).toHaveLength(0);

    localStorage.setItem('digital_wallet_last_activity', String(Date.now() - 90_500));
    service.renewIfOlderThan(0);
    const req = await refreshRequest();
    expect(req.request.headers.get('X-Idle-Seconds')).toBe('90');
    req.flush({ accessToken: 'access-2', tokenType: 'Bearer', expiresIn: 900 });
    await vi.waitFor(() => expect(service.accessToken()).toBe('access-2'));
  });

  it('shares one refresh request between concurrent callers', async () => {
    login();
    const both = Promise.all([
      firstValueFrom(service.refresh()),
      firstValueFrom(service.refresh()),
    ]);

    const req = await refreshRequest();
    expect(req.request.body).toBeNull();
    req.flush({ accessToken: 'access-2', tokenType: 'Bearer', expiresIn: 900 });

    expect((await both).map((r) => r.accessToken)).toEqual(['access-2', 'access-2']);
    expect(service.accessToken()).toBe('access-2');

    // After completion, the next refresh is a new request using the rotated token.
    const next = firstValueFrom(service.refresh());
    (await refreshRequest()).flush({
      accessToken: 'access-3',
      tokenType: 'Bearer',
      expiresIn: 900,
    });
    expect((await next).accessToken).toBe('access-3');
  });

  it('waits for its turn when another tab is renewing the session', async () => {
    login();
    let otherTabIsDone!: () => void;
    const request = vi.fn(async (_name: string, work: () => Promise<unknown>) => {
      await new Promise<void>((resolve) => (otherTabIsDone = resolve));
      return work();
    });
    vi.stubGlobal('navigator', { locks: { request } });

    const refreshed = firstValueFrom(service.refresh());
    expect(http.match('/api/v1/auth/refresh')).toHaveLength(0);
    otherTabIsDone();
    (await refreshRequest()).flush({
      accessToken: 'access-2',
      tokenType: 'Bearer',
      expiresIn: 900,
    });
    expect((await refreshed).accessToken).toBe('access-2');
    vi.unstubAllGlobals();
  });

  it('stays signed in when the refresh fails for another reason than a refusal', async () => {
    login();
    const refreshed = firstValueFrom(service.refresh());
    (await refreshRequest()).flush(null, { status: 503, statusText: 'Unavailable' });
    await expect(refreshed).rejects.toMatchObject({ status: 503 });
    expect(service.isAuthenticated()).toBe(true);
  });

  it('revokes the refresh token on the server and clears the local session on logout', () => {
    login();

    service.logout(false);

    const req = http.expectOne('/api/v1/auth/logout');
    expect(req.request.body).toBeNull();
    req.flush(null, { status: 204, statusText: 'No Content' });
    expect(service.isAuthenticated()).toBe(false);
    expect(localStorage.getItem(STORAGE_KEY)).toBeNull();
  });

  it('clears the local session even when the logout call fails', () => {
    login();

    service.logout(false);

    http.expectOne('/api/v1/auth/logout').flush(null, { status: 500, statusText: 'Server Error' });
    expect(service.isAuthenticated()).toBe(false);
  });

  it('does not call the server on logout without a session', () => {
    service.logout(false);

    expect(http.match('/api/v1/auth/logout')).toHaveLength(0);
    expect(service.isAuthenticated()).toBe(false);
  });

  it('runs the feature cleanup hooks on logout', () => {
    const cleared: string[] = [];
    TestBed.inject(SessionCleanupService).register(() => cleared.push('pending-transfer'));
    login();

    service.logout(false);

    http.expectOne('/api/v1/auth/logout').flush(null, { status: 204, statusText: 'No Content' });
    expect(cleared).toEqual(['pending-transfer']);
  });
});
