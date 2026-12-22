import { TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';
import { SessionCleanupService } from '../../../core/session/session-cleanup.service';
import { PendingTransfer, TransferSessionService } from './transfer-session.service';

const pendingTransfer: PendingTransfer = {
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
};

describe('TransferSessionService', () => {
  it('saves, retrieves, and clears a pending transfer', () => {
    const svc = TestBed.inject(TransferSessionService);
    expect(svc.get()).toBeNull();
    svc.save(pendingTransfer);
    expect(svc.get()?.amount).toBe(100);
    svc.clear();
    expect(svc.get()).toBeNull();
  });

  it('is cleared by the logout cleanup hook', () => {
    const svc = TestBed.inject(TransferSessionService);
    svc.save(pendingTransfer);

    TestBed.inject(SessionCleanupService).clearAll();

    expect(svc.get()).toBeNull();
  });
});
