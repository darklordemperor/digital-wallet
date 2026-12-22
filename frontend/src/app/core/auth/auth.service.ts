import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, finalize, of, shareReplay, tap } from 'rxjs';
import { CardTopupSessionService } from '../../features/dashboard/card-topup-session.service';
import { TransferSessionService } from '../../features/transfer/transfer-session.service';
import { SILENT_ERRORS } from '../errors/http-error';
import { SessionCleanupService } from '../session/session-cleanup.service';
import {
  AuthResponse,
  LoginResponse,
  RefreshResponse,
  UserSummary,
  isMfaChallenge,
  UserRole,
} from '../models/wallet.models';

interface StoredSession {
  accessToken: string;
  refreshToken: string;
  user: UserSummary;
  walletId: string;
}

const STORAGE_KEY = 'digital_wallet_session_v1';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly transferSession = inject(TransferSessionService);
  private readonly cardTopupSession = inject(CardTopupSessionService);
  private readonly sessionCleanup = inject(SessionCleanupService);

  private readonly sessionSignal = signal<StoredSession | null>(this.loadSession());
  private refreshInFlight: Observable<RefreshResponse> | null = null;

  readonly session = this.sessionSignal.asReadonly();
  readonly user = computed(() => this.sessionSignal()?.user ?? null);
  readonly accessToken = computed(() => this.sessionSignal()?.accessToken ?? null);
  readonly isAuthenticated = computed(() => this.sessionSignal() !== null);
  /** UI hint only: the backend enforces ROLE_ADMIN on every /api/v1/admin call. */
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
          this.sessionSignal.set(this.loadSession());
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

  /** Second step: a 6-digit code or a recovery code. */
  loginMfa(challengeToken: string, code: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/v1/auth/login/mfa', { challengeToken, code: code.trim() })
      .pipe(tap((res) => this.saveAuthResponse(res)));
  }

  /**
   * Rotates the refresh token. Concurrent callers share one in-flight request: the backend treats a
   * second use of the same (now rotated) refresh token as theft and revokes every session.
   */
  refresh(): Observable<RefreshResponse> {
    if (this.refreshInFlight) {
      return this.refreshInFlight;
    }
    const current = this.sessionSignal();
    // Another open tab may have already rotated the token; adopt it instead of replaying a stale token.
    const latest = this.loadSession();
    if (latest && current && latest.accessToken !== current.accessToken) {
      this.sessionSignal.set(latest);
      return of({
        accessToken: latest.accessToken,
        refreshToken: latest.refreshToken,
        tokenType: 'Bearer',
        expiresIn: 0,
      });
    }
    const refreshToken = (latest ?? current)?.refreshToken ?? '';
    this.refreshInFlight = this.http
      .post<RefreshResponse>('/api/v1/auth/refresh', { refreshToken })
      .pipe(
        tap((res) => {
          if (!current) {
            return;
          }
          const updated: StoredSession = {
            ...current,
            accessToken: res.accessToken,
            refreshToken: res.refreshToken,
          };
          this.persistSession(updated);
        }),
        finalize(() => {
          this.refreshInFlight = null;
        }),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    return this.refreshInFlight;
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

  logout(redirect = true): void {
    const refreshToken = this.sessionSignal()?.refreshToken;
    if (refreshToken) {
      // Best effort: revoke server-side; the local session is cleared regardless of the outcome.
      this.http
        .post<void>(
          '/api/v1/auth/logout',
          { refreshToken },
          { context: new HttpContext().set(SILENT_ERRORS, true) },
        )
        .subscribe({ error: () => undefined });
    }
    // Features clear their per-user drafts (pending transfer, pending card top-up) through this hook.
    this.transferSession.clear();
    this.cardTopupSession.clear();
    this.sessionCleanup.clearAll();
    this.sessionSignal.set(null);
    if (typeof localStorage !== 'undefined') {
      localStorage.removeItem(STORAGE_KEY);
    }
    if (redirect) {
      void this.router.navigate(['/auth/login']);
    }
  }

  private saveAuthResponse(res: AuthResponse): void {
    this.persistSession({
      accessToken: res.accessToken,
      refreshToken: res.refreshToken,
      user: res.user,
      walletId: res.walletId,
    });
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
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) {
        return null;
      }
      const parsed = JSON.parse(raw) as Partial<StoredSession>;
      if (parsed.accessToken && parsed.refreshToken && parsed.user && parsed.walletId) {
        return parsed as StoredSession;
      }
      return null;
    } catch {
      return null;
    }
  }
}
