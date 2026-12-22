import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthResponse } from '../models/wallet.models';
import { SessionCleanupService } from '../session/session-cleanup.service';
import { AuthService } from './auth.service';

const STORAGE_KEY = 'digital_wallet_session_v2';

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

  function login(): void {
    service.login('alice@example.com', 'secret-password').subscribe();
    http.expectOne('/api/v1/auth/login').flush(loginResponse);
  }

  it('stores the session after login', () => {
    login();

    expect(service.isAuthenticated()).toBe(true);
    expect(service.accessToken()).toBe('access-1');
    expect(JSON.parse(localStorage.getItem(STORAGE_KEY) ?? '{}').accessToken).toBe('access-1');
  });

  it('deletes a session stored with a refresh token by an older version', () => {
    const old = 'digital_wallet_session_v1';
    localStorage.setItem(old, JSON.stringify({ ...loginResponse, refreshToken: 'refresh-1' }));
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);

    expect(service.isAuthenticated()).toBe(false);
    expect(localStorage.getItem(old)).toBeNull();
  });

  it('sends the CSRF token the server set with the refresh cookie', () => {
    login();
    document.cookie = 'XSRF-TOKEN=csrf-1; path=/';

    service.refresh().subscribe();

    const req = http.expectOne('/api/v1/auth/refresh');
    expect(req.request.headers.get('X-XSRF-TOKEN')).toBe('csrf-1');
    req.flush({ accessToken: 'access-2', tokenType: 'Bearer', expiresIn: 900 });
    document.cookie = 'XSRF-TOKEN=; path=/; max-age=0';
  });

  it('shares one refresh request between concurrent callers', () => {
    login();
    const results: string[] = [];

    service.refresh().subscribe((r) => results.push(r.accessToken));
    service.refresh().subscribe((r) => results.push(r.accessToken));

    const req = http.expectOne('/api/v1/auth/refresh');
    expect(req.request.body).toBeNull();
    req.flush({
      accessToken: 'access-2',
      tokenType: 'Bearer',
      expiresIn: 900,
    });

    expect(results).toEqual(['access-2', 'access-2']);
    expect(service.accessToken()).toBe('access-2');

    // After completion, the next refresh is a new request using the rotated token.
    service.refresh().subscribe();
    const next = http.expectOne('/api/v1/auth/refresh');
    expect(next.request.body).toBeNull();
    next.flush({
      accessToken: 'access-3',
      tokenType: 'Bearer',
      expiresIn: 900,
    });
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
