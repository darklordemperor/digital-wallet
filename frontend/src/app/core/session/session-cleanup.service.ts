import { Injectable } from '@angular/core';

/**
 * Logout hook that keeps the dependency direction clean: `core` never imports a feature to clear it.
 * A feature service that holds per-user data registers a callback (typically in its constructor), and
 * `AuthService.logout()` runs every registered callback before the session is dropped.
 *
 * A service that was never created has nothing to clear, so lazy registration is enough.
 */
@Injectable({ providedIn: 'root' })
export class SessionCleanupService {
  private readonly callbacks = new Set<() => void>();

  /** Returns a function that unregisters the callback. */
  register(callback: () => void): () => void {
    this.callbacks.add(callback);
    return () => this.callbacks.delete(callback);
  }

  /** Runs every callback; one failing callback must not stop the others or the logout. */
  clearAll(): void {
    for (const callback of this.callbacks) {
      try {
        callback();
      } catch (err) {
        console.error('Session cleanup callback failed', err);
      }
    }
  }
}
