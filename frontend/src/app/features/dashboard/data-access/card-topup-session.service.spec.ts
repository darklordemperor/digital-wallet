import { TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';
import { CardTopupIntentView } from '../../../core/models/wallet.models';
import { SessionCleanupService } from '../../../core/session/session-cleanup.service';
import { CardTopupSessionService } from './card-topup-session.service';

function pendingIntent(): CardTopupIntentView {
  return {
    intentId: 'i-1',
    status: 'PENDING_3DS',
    amount: 500,
    cardBrand: 'VISA',
    cardLast4: '4242',
    expMonth: 12,
    expYear: 2030,
    holderName: 'Alice',
    otpReference: 'ABCD',
    maskedEmail: 'a***@wallet.demo',
    expiresAt: new Date(Date.now() + 60_000).toISOString(),
    providerEventId: null,
    failureReason: null,
    topupId: null,
    balanceAfter: null,
  };
}

describe('CardTopupSessionService', () => {
  it('only keeps non-expired PENDING_3DS intents', () => {
    const svc = TestBed.inject(CardTopupSessionService);
    svc.save(pendingIntent());
    expect(svc.get()?.intentId).toBe('i-1');

    // Non-pending status clears it
    svc.save({ ...svc.get()!, status: 'SUCCEEDED' });
    expect(svc.get()).toBeNull();
  });

  it('is cleared by the logout cleanup hook', () => {
    const svc = TestBed.inject(CardTopupSessionService);
    svc.save(pendingIntent());

    TestBed.inject(SessionCleanupService).clearAll();

    expect(svc.get()).toBeNull();
  });
});
