import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { TransferResponse, WalletSummary } from '../../core/models/wallet.models';
import { WalletApiService } from '../../core/services/wallet-api.service';
import { TransferComponent } from './transfer.component';

describe('TransferComponent idempotency key lifecycle', () => {
  let keyCounter = 0;

  const mockWallet: WalletSummary = {
    walletId: 'w-1',
    email: 'alice@example.com',
    fullName: 'Alice',
    balance: 1000,
    currency: 'THB',
    status: 'ACTIVE',
    updatedAt: '2026-12-17T08:00:00Z',
  };

  const mockTransferResponse: TransferResponse = {
    transferId: 'tx-1',
    fromWalletId: 'w-1',
    toWalletId: 'w-2',
    recipientEmail: 'bob@example.com',
    amount: 250,
    balanceAfter: 750,
    note: 'Lunch',
    status: 'COMPLETED',
    createdAt: '2026-12-17T08:01:00Z',
  };

  let transferSpy: ReturnType<typeof vi.fn>;

  beforeEach(async () => {
    keyCounter = 0;
    transferSpy = vi.fn();

    await TestBed.configureTestingModule({
      imports: [TransferComponent],
      providers: [
        provideRouter([]),
        {
          provide: WalletApiService,
          useValue: {
            getMyWallet: () => of(mockWallet),
            transfer: transferSpy,
            generateIdempotencyKey: (prefix: string) => `${prefix}-key-${++keyCounter}`,
          },
        },
      ],
    }).compileComponents();
  });

  it('reuses idempotency key on retry and renews it on form change or success', () => {
    const fixture = TestBed.createComponent(TransferComponent);
    const component = fixture.componentInstance;
    fixture.detectChanges();

    const initialKey = component.idempotencyKey();
    expect(initialKey).toBe('tx-key-1');

    // Fill form -> valueChanges renews key
    (component as unknown as { form: { patchValue: (v: unknown) => void } }).form.patchValue({
      recipientEmail: 'bob@example.com',
      amount: 250,
      note: 'Lunch',
    });
    const keyAfterEdit = component.idempotencyKey();
    expect(keyAfterEdit).not.toBe(initialKey);

    // First attempt fails -> retry must reuse the exact same key
    transferSpy.mockReturnValueOnce(
      throwError(
        () => new HttpErrorResponse({ status: 503, error: { detail: 'Temporary error' } }),
      ),
    );
    (component as unknown as { confirmTransfer: () => void }).confirmTransfer();
    expect(transferSpy).toHaveBeenCalledWith('bob@example.com', 250, 'Lunch', keyAfterEdit);
    expect(component.idempotencyKey()).toBe(keyAfterEdit);

    // Retry succeeds -> same key sent, then key is renewed afterwards
    transferSpy.mockReturnValueOnce(of(mockTransferResponse));
    (component as unknown as { confirmTransfer: () => void }).confirmTransfer();
    expect(transferSpy).toHaveBeenLastCalledWith('bob@example.com', 250, 'Lunch', keyAfterEdit);
    expect(component.idempotencyKey()).not.toBe(keyAfterEdit);
  });
});
