import { HttpClient, HttpContext, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, finalize, firstValueFrom, from, shareReplay, switchMap, tap } from 'rxjs';
import { SILENT_ERRORS } from '../errors/http-error';
import { idleSeconds } from '../session/last-activity';
import { PasskeyRequestOptions, signWithPasskey } from './passkeys';
import { SessionCleanupService } from '../session/session-cleanup.service';
import {
  AuthResponse,
  LoginResponse,
  RefreshResponse,
  UserSummary,
  isMfaChallenge,
  UserRole,
} from '../models/wallet.models';

/**
 * What a reload needs to show the right page. No tokens: the refresh token is in an HttpOnly cookie that scripts
 * cannot read, and the access token is only in memory. After a reload the first API call gets a new one.
 */
interface StoredSession {
  user: UserSummary;
  walletId: string;
}

const STORAGE_KEY = 'digital_wallet_session_v3';
/** These also stored tokens. They are deleted on sight, so those users sign in once more. */
const OLD_STORAGE_KEYS = ['digital_wallet_session_v1', 'digital_wallet_session_v2'];
/** Held while a tab renews the session, because all tabs share one refresh token cookie. */
const REFRESH_LOCK = 'digital_wallet_refresh';

/** Why the user is on the login page without having asked for it. */
export type SignOutNotice = 'idle' | 'expired';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly sessionCleanup = inject(SessionCleanupService);

  private readonly sessionSignal = signal<StoredSession | null>(this.loadSession());
  private readonly accessTokenSignal = signal<string | null>(null);
  private accessTokenAt = 0;
  private refreshInFlight: Observable<RefreshResponse> | null = null;

  private readonly signOutNoticeSignal = signal<SignOutNotice | null>(null);

  readonly signOutNotice = this.signOutNoticeSignal.asReadonly();
  readonly session = this.sessionSignal.asReadonly();
  readonly user = computed(() => this.sessionSignal()?.user ?? null);
  /** Null when signed out, and after a reload until the first refresh. */
  readonly accessToken = this.accessTokenSignal.asReadonly();
  readonly isAuthenticated = computed(() => this.sessionSignal() !== null);
  /** Current role, null when signed out; sessions stored before roles existed count as USER. */
  readonly role = computed<UserRole | null>(() => {
    const session = this.sessionSignal();
    return session ? (session.user.role ?? 'USER') : null;
  });
  readonly isAdmin = computed(() => this.role() === 'ADMIN');

  constructor() {
    if (typeof window !== 'undefined') {
      window.addEventListener('storage', (event) => {
        if (event.key === STORAGE_KEY) {
          this.adoptSessionOfOtherTab(this.loadSession());
        }
      });
    }
  }

  register(email: string, password: string, fullName: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/v1/auth/register', { email, password, fullName })
      .pipe(tap((res) => this.saveAuthResponse(res)));
  }

  /** Password step. With 2FA on, the response is a challenge and no session is stored yet. */
  login(email: string, password: string): Observable<LoginResponse> {
    return this.http.post<LoginResponse>('/api/v1/auth/login', { email, password }).pipe(
      tap((res) => {
        if (!isMfaChallenge(res)) {
          this.saveAuthResponse(res);
        }
      }),
    );
  }

  /** The answer is the same whether the address has an account or not. */
  forgotPassword(email: string): Observable<void> {
    return this.http.post<void>('/api/v1/auth/password/forgot', { email });
  }

  resetPassword(token: string, newPassword: string): Observable<void> {
    return this.http.post<void>('/api/v1/auth/password/reset', { token, newPassword });
  }

  verifyEmail(token: string): Observable<void> {
    return this.http.post<void>('/api/v1/auth/email/verify', { token });
  }

  /** Second step: a 6-digit code or a recovery code. */
  loginMfa(challengeToken: string, code: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/v1/auth/login/mfa', { challengeToken, code: code.trim() })
      .pipe(tap((res) => this.saveAuthResponse(res)));
  }

  /** The device knows the account, so there is no email to type. Also replaces the 2FA code. */
  loginWithPasskey(): Observable<AuthResponse> {
    return this.http.post<PasskeyRequestOptions>('/api/v1/auth/passkey/options', null).pipe(
      switchMap((options) => signWithPasskey(options)),
      switchMap((credential) =>
        this.http.post<AuthResponse>('/api/v1/auth/passkey', { credential }),
      ),
      tap((res) => this.saveAuthResponse(res)),
    );
  }

  /**
   * Rotates the refresh token. Callers in this tab share one request, and tabs take turns: the backend treats a
   * later use of a rotated refresh token as theft and revokes every session.
   */
  refresh(): Observable<RefreshResponse> {
    this.refreshInFlight ??= from(this.withRefreshLock(() => this.requestRefresh())).pipe(
      finalize(() => {
        this.refreshInFlight = null;
      }),
      shareReplay({ bufferSize: 1, refCount: false }),
    );
    return this.refreshInFlight;
  }

  /** Without this, a user who only reads would send nothing for so long that the server ends the session. */
  renewIfOlderThan(ageMs: number): void {
    if (this.accessToken() !== null && Date.now() - this.accessTokenAt >= ageMs) {
      // Not again for every movement if it fails.
      this.accessTokenAt = Date.now();
      this.refresh().subscribe({ error: () => undefined });
    }
  }

  private setAccessToken(token: string): void {
    this.accessTokenAt = Date.now();
    this.accessTokenSignal.set(token);
  }

  private async requestRefresh(): Promise<RefreshResponse> {
    const userId = this.sessionSignal()?.user.id;
    // The browser adds the refresh token cookie, and HttpClient copies XSRF-TOKEN into X-XSRF-TOKEN.
    const res = await firstValueFrom(
      this.http.post<RefreshResponse>('/api/v1/auth/refresh', null, {
        headers: { 'X-Idle-Seconds': String(idleSeconds()) },
      }),
    ).catch((error: unknown) => {
      // Only the server's "no" ends the session. A network error or a busy server does not.
      if (error instanceof HttpErrorResponse && (error.status === 401 || error.status === 403)) {
        this.logout(true, 'expired');
      }
      throw error;
    });
    // Signed out, or signed in as someone else, while the request was running.
    if (userId && this.sessionSignal()?.user.id === userId) {
      this.setAccessToken(res.accessToken);
    }
    return res;
  }

  /** Browsers offer locks on HTTPS and localhost only, the same places where the session cookies work. */
  private withRefreshLock<T>(work: () => Promise<T>): Promise<T> {
    const locks = typeof navigator === 'undefined' ? undefined : navigator.locks;
    return locks ? (locks.request(REFRESH_LOCK, work) as Promise<T>) : work();
  }

  updateUserFullName(fullName: string): void {
    const current = this.sessionSignal();
    if (!current || current.user.fullName === fullName) {
      return;
    }
    this.persistSession({
      ...current,
      user: { ...current.user, fullName },
    });
  }

  logout(redirect = true, notice: SignOutNotice | null = null): void {
    if (this.sessionSignal()) {
      // Best effort: revoke server-side; the local session is cleared regardless of the outcome.
      this.http
        .post<void>('/api/v1/auth/logout', null, {
          context: new HttpContext().set(SILENT_ERRORS, true),
        })
        .subscribe({ error: () => undefined });
    }
    // Features clear their per-user drafts (pending transfer, pending card top-up) through this hook.
    this.sessionCleanup.clearAll();
    this.accessTokenSignal.set(null);
    this.sessionSignal.set(null);
    this.signOutNoticeSignal.set(notice);
    if (typeof localStorage !== 'undefined') {
      localStorage.removeItem(STORAGE_KEY);
    }
    if (redirect) {
      void this.router.navigate(['/auth/login']);
    }
  }

  private saveAuthResponse(res: AuthResponse): void {
    this.signOutNoticeSignal.set(null);
    this.setAccessToken(res.accessToken);
    this.persistSession({
      user: res.user,
      walletId: res.walletId,
    });
  }

  /** Sign-out and sign-in in another tab count here too. A token of the previous user must not be used again. */
  private adoptSessionOfOtherTab(session: StoredSession | null): void {
    if (session?.user.id !== this.sessionSignal()?.user.id) {
      this.accessTokenSignal.set(null);
    }
    const signedOut = !session && this.sessionSignal() !== null;
    this.sessionSignal.set(session);
    if (signedOut) {
      // Do not leave balances on the screen of this tab.
      this.sessionCleanup.clearAll();
      void this.router.navigate(['/auth/login']);
    }
  }

  private persistSession(session: StoredSession): void {
    this.sessionSignal.set(session);
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
    }
  }

  private loadSession(): StoredSession | null {
    if (typeof localStorage === 'undefined') {
      return null;
    }
    try {
      OLD_STORAGE_KEYS.forEach((key) => localStorage.removeItem(key));
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) {
        return null;
      }
      const parsed = JSON.parse(raw) as Partial<StoredSession>;
      if (parsed.user && parsed.walletId) {
        return parsed as StoredSession;
      }
      return null;
    } catch {
      return null;
    }
  }
}
