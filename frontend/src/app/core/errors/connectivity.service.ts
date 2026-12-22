import { DOCUMENT } from '@angular/common';
import { Injectable, inject, signal } from '@angular/core';

/**
 * Offline state from the browser's online/offline events, corrected by real traffic: a request that never reached
 * the server marks us offline, the next successful response marks us online again.
 */
@Injectable({ providedIn: 'root' })
export class ConnectivityService {
  private readonly onlineSignal = signal(true);
  readonly online = this.onlineSignal.asReadonly();

  constructor() {
    const win = inject(DOCUMENT).defaultView;
    if (win) {
      this.onlineSignal.set(win.navigator.onLine !== false);
      win.addEventListener('online', () => this.onlineSignal.set(true));
      win.addEventListener('offline', () => this.onlineSignal.set(false));
    }
  }

  markOffline(): void {
    this.onlineSignal.set(false);
  }

  markOnline(): void {
    if (!this.onlineSignal()) {
      this.onlineSignal.set(true);
    }
  }
}
