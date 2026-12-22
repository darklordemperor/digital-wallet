import { Injectable, inject } from '@angular/core';
import { CardTopupIntentEntity } from '../../../domain/entities/card/card-topup.entity';
import { SessionCleanupService } from '../../../core/session/session-cleanup.service';

/**
 * Keeps an in-progress PENDING_3DS card top-up intent alive when the user navigates to /mailbox
 * to inspect the mock 3DS OTP and returns to /dashboard.
 */
@Injectable({ providedIn: 'root' })
export class CardTopupSessionService {
  private pending: CardTopupIntentEntity | null = null;

  constructor() {
    // Cleared on logout without core importing this feature.
    inject(SessionCleanupService).register(() => this.clear());
  }

  save(intent: CardTopupIntentEntity): void {
    this.pending = intent.status === 'PENDING_3DS' ? intent : null;
  }

  get(): CardTopupIntentEntity | null {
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
