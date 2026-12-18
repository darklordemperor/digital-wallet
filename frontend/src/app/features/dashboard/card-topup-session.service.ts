import { Injectable } from '@angular/core';
import { CardTopupIntentView } from '../../core/models/wallet.models';

/**
 * Keeps an in-progress PENDING_3DS card top-up intent alive when the user navigates to /mailbox
 * to inspect the mock 3DS OTP and returns to /dashboard.
 */
@Injectable({ providedIn: 'root' })
export class CardTopupSessionService {
  private pending: CardTopupIntentView | null = null;

  save(intent: CardTopupIntentView): void {
    this.pending = intent.status === 'PENDING_3DS' ? intent : null;
  }

  get(): CardTopupIntentView | null {
    if (!this.pending) {
      return null;
    }
    if (this.pending.expiresAt && Date.parse(this.pending.expiresAt) <= Date.now()) {
      this.pending = null;
      return null;
    }
    return this.pending;
  }

  clear(): void {
    this.pending = null;
  }
}
