import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, finalize, shareReplay, tap } from 'rxjs';
import { AuthResponse, RefreshResponse, UserSummary } from '../models/wallet.models';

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

  private readonly sessionSignal = signal<StoredSession | null>(this.loadSession());
  private refreshInFlight: Observable<RefreshResponse> | null = null;

  readonly session = this.sessionSignal.asReadonly();
  readonly user = computed(() => this.sessionSignal()?.user ?? null);
  readonly accessToken = computed(() => this.sessionSignal()?.accessToken ?? null);
  readonly isAuthenticated = computed(() => this.sessionSignal() !== null);
  /** UI hint only: the backend enforces ROLE_ADMIN on every /api/v1/admin call. */
  readonly isAdmin = computed(() => this.sessionSignal()?.user.role === 'ADMIN');

  register(email: string, password: string, fullName: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/v1/auth/register', { email, password, fullName })
      .pipe(tap((res) => this.saveAuthResponse(res)));
  }

  login(email: string, password: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/v1/auth/login', { email, password })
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
    const refreshToken = current?.refreshToken ?? '';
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

  logout(redirect = true): void {
    const refreshToken = this.sessionSignal()?.refreshToken;
    if (refreshToken) {
      // Best effort: revoke server-side; the local session is cleared regardless of the outcome.
      this.http
        .post<void>('/api/v1/auth/logout', { refreshToken })
        .subscribe({ error: () => undefined });
    }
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
