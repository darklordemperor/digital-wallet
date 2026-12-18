import { describe, expect, it } from 'vitest';
import { CardTopupSessionService } from '../dashboard/card-topup-session.service';
import { TransferSessionService } from './transfer-session.service';

describe('Session persistence services', () => {
  it('TransferSessionService saves, retrieves, and clears pending transfer', () => {
    const svc = new TransferSessionService();
    expect(svc.get()).toBeNull();
    svc.save({
      recipient: { type: 'BANK_ACCOUNT', bankCode: '014', value: '222-2-22222-2' },
      amount: 100,
      note: 'Coffee',
      preview: {
        type: 'BANK_ACCOUNT',
        bankCode: '014',
        maskedValue: 'xxx-x-x2222-x',
        maskedName: 'Bob N***',
      },
      otpInfo: null,
      otpRequired: false,
      idempotencyKey: 'tx-1',
      saveRecipient: false,
      nickname: '',
    });
    expect(svc.get()?.amount).toBe(100);
    svc.clear();
    expect(svc.get()).toBeNull();
  });

  it('CardTopupSessionService only keeps non-expired PENDING_3DS intents', () => {
    const svc = new CardTopupSessionService();
    const future = new Date(Date.now() + 60_000).toISOString();
    svc.save({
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
      expiresAt: future,
      providerEventId: null,
      failureReason: null,
      topupId: null,
      balanceAfter: null,
    });
    expect(svc.get()?.intentId).toBe('i-1');

    // Non-pending status clears it
    svc.save({ ...svc.get()!, status: 'SUCCEEDED' });
    expect(svc.get()).toBeNull();
  });
});
