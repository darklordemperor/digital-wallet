import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { AuthService } from '../auth/auth.service';
import { LAST_ACTIVITY_KEY, lastActivity } from './last-activity';

export const IDLE_LIMIT_MS = 15 * 60 * 1000;
export const IDLE_WARNING_MS = 60 * 1000;

/** The token is renewed after this much activity, which also tells the server that somebody is there. */
const RENEW_AFTER_MS = 10 * 60 * 1000;

const EVENTS = ['pointermove', 'pointerdown', 'keydown', 'wheel', 'touchstart'] as const;

/**
 * Signs the user out after a while without mouse, touch or keyboard. Requests do not count: the page renews its token
 * and its live updates by itself, also when nobody is there. The backend has the same limit and learns the idle time
 * with every renewal; it also limits the whole session.
 *
 * The time of the last activity is in localStorage, so working in one tab keeps the others alive, and a browser that
 * was closed for longer than the limit asks for the password again.
 */
@Injectable({ providedIn: 'root' })
export class IdleSessionService {
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);

  private readonly remainingMs = signal(IDLE_LIMIT_MS);
  private lastActivity = Date.now();

  readonly warning = computed(
    () => this.auth.isAuthenticated() && this.remainingMs() <= IDLE_WARNING_MS,
  );
  readonly secondsLeft = computed(() => Math.max(0, Math.ceil(this.remainingMs() / 1000)));

  /** Runs before the first navigation, so an old session never shows a page. */
  start(): void {
    const stored = lastActivity();
    if (stored === null) {
      this.record();
    } else {
      this.lastActivity = stored;
    }
    this.check();

    const onActivity = (): void => this.onActivity();
    const check = (): void => this.check();
    EVENTS.forEach((name) =>
      window.addEventListener(name, onActivity, { passive: true, capture: true }),
    );
    document.addEventListener('visibilitychange', check);
    const timer = setInterval(check, 1000);
    this.destroyRef.onDestroy(() => {
      EVENTS.forEach((name) => window.removeEventListener(name, onActivity, { capture: true }));
      document.removeEventListener('visibilitychange', check);
      clearInterval(timer);
    });
  }

  /** The answer to the warning. */
  stay(): void {
    this.record();
    this.check();
  }

  private onActivity(): void {
    // After sleep the first movement can come before the timer. It must not revive a session that is over.
    this.check();
    // Only the button answers the warning. If a movement closed it, the click would hit the page below.
    if (!this.warning() && Date.now() - this.lastActivity >= 1000) {
      this.record();
      this.auth.renewIfOlderThan(RENEW_AFTER_MS);
    }
  }

  private check(): void {
    this.lastActivity = Math.max(this.lastActivity, lastActivity() ?? 0);
    const remaining = this.lastActivity + IDLE_LIMIT_MS - Date.now();
    if (!this.auth.isAuthenticated()) {
      this.remainingMs.set(IDLE_LIMIT_MS);
      return;
    }
    if (remaining <= 0) {
      this.auth.logout(true, 'idle');
      return;
    }
    // Whole seconds, and nothing at all before the warning: every change renders the page.
    this.remainingMs.set(
      remaining > IDLE_WARNING_MS ? IDLE_LIMIT_MS : Math.ceil(remaining / 1000) * 1000,
    );
  }

  private record(): void {
    this.lastActivity = Date.now();
    localStorage.setItem(LAST_ACTIVITY_KEY, String(this.lastActivity));
  }
}
