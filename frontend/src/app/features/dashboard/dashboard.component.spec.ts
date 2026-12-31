import { HttpErrorResponse } from '@angular/common/http';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { WalletApiService } from '../../core/api/wallet-api.service';
import { NotificationStreamService } from '../../core/notifications/notification-stream.service';
import { WalletFacade } from '../../core/state/wallet';
import { DashboardComponent } from './dashboard.component';

describe('DashboardComponent', () => {
  const received = {
    id: 'e-1',
    entryType: 'TRANSFER_IN',
    direction: 'CREDIT',
    amount: 250,
    balanceAfter: 1250,
    counterpartyEmail: 'bob@example.com',
    referenceId: 't-1',
    note: 'Lunch',
    createdAt: '2026-12-17T08:00:00Z',
  };
  const wallet = {
    walletId: 'w-1',
    email: 'alice@example.com',
    fullName: 'Alice',
    balance: 1000,
    currency: 'THB',
    status: 'ACTIVE',
    updatedAt: '2026-12-17T08:00:00Z',
  };

  let api: Record<string, ReturnType<typeof vi.fn>>;
  const loadWallet = vi.fn();
  const latestNotification = signal<unknown>(null);
  let fixture: ComponentFixture<DashboardComponent>;
  let root: HTMLElement;

  beforeEach(() => {
    let keys = 0;
    loadWallet.mockReset();
    latestNotification.set(null);
    api = {
      topup: vi.fn((amount: number) => of({ topupId: 'tu-1', amount, balanceAfter: 2000 })),
      getTransactions: vi.fn(() => of({ items: [received], page: 0, size: 5, totalPages: 1 })),
      getDailySummary: vi.fn(() =>
        of({
          days: 7,
          items: [
            { date: '2026-12-16', totalIn: 100, totalOut: 50, transferCount: 2 },
            { date: '2026-12-17', totalIn: 200, totalOut: 0, transferCount: 1 },
          ],
        }),
      ),
      listFavorites: vi.fn(() => of([])),
      listSavedCards: vi.fn(() => of([])),
      generateIdempotencyKey: vi.fn((prefix: string) => `${prefix}-${++keys}`),
    };
    TestBed.configureTestingModule({
      imports: [DashboardComponent],
      providers: [
        provideRouter([]),
        { provide: WalletApiService, useValue: api },
        { provide: NotificationStreamService, useValue: { latestNotification } },
        {
          provide: WalletFacade,
          useValue: {
            wallet: signal(wallet),
            loading: signal(false),
            error: signal(null),
            load: loadWallet,
          },
        },
      ],
    });
    fixture = TestBed.createComponent(DashboardComponent);
    root = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  function topUp(): void {
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  function setAmount(value: string): void {
    const input = root.querySelector<HTMLInputElement>('#topup-amount')!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function click(label: string): void {
    Array.from(root.querySelectorAll('button'))
      .find((b) => b.textContent?.trim() === label)!
      .click();
    fixture.detectChanges();
  }

  const sentKeys = () => api['topup'].mock.calls.map((call) => call[1]);

  it('shows the latest transactions and the totals of seven days', () => {
    expect(api['getTransactions']).toHaveBeenCalledWith({ page: 0, size: 5 });
    expect(api['getDailySummary']).toHaveBeenCalledWith(7);
    expect(root.textContent).toContain('From bob@example.com');
    expect(root.textContent).toContain('Received');
    expect(root.textContent).toContain('+250.00');
    expect(root.textContent).toContain('300.00');
    expect(root.querySelectorAll('[title^="In: "]')).toHaveLength(2);
    expect(root.querySelector<HTMLElement>('[title^="In: "]')!.style.height).toBe('50%');
  });

  it('credits the chosen amount and reads everything again', () => {
    loadWallet.mockClear();
    click('+500');

    topUp();

    expect(api['topup']).toHaveBeenCalledWith(500, expect.stringMatching(/^topup-/));
    expect(root.querySelector('[role="status"]')?.textContent).toContain('500.00');
    expect(loadWallet).toHaveBeenCalledTimes(1);
    expect(api['getTransactions']).toHaveBeenCalledTimes(2);
    expect(api['getDailySummary']).toHaveBeenCalledTimes(2);
  });

  it('sends the same key again after a lost connection, and a new one after success', () => {
    api['topup'].mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 0 })));

    topUp();
    expect(root.querySelector('[role="alert"]')?.textContent).toContain(
      'it will never be credited twice',
    );
    topUp();
    topUp();

    const keys = sentKeys();
    expect(keys[1]).toBe(keys[0]);
    expect(keys[2]).not.toBe(keys[1]);
  });

  it('uses a new key for another amount', () => {
    api['topup'].mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 0 })));
    topUp();

    setAmount('750');
    topUp();

    const keys = sentKeys();
    expect(keys[1]).not.toBe(keys[0]);
    expect(api['topup']).toHaveBeenLastCalledWith(750, keys[1]);
  });

  it('shows why a top-up was refused', () => {
    api['topup'].mockReturnValue(
      throwError(
        () => new HttpErrorResponse({ status: 422, error: { detail: 'Wallet is frozen.' } }),
      ),
    );

    topUp();

    expect(root.querySelector('[role="alert"]')?.textContent?.trim()).toBe('Wallet is frozen.');
  });

  it('sends nothing for an amount of zero', () => {
    setAmount('0');

    topUp();

    expect(api['topup']).not.toHaveBeenCalled();
  });

  it('reads everything again when money arrives', () => {
    loadWallet.mockClear();

    latestNotification.set({ id: 'n-1' });
    fixture.detectChanges();

    expect(loadWallet).toHaveBeenCalledTimes(1);
    expect(api['getTransactions']).toHaveBeenCalledTimes(2);
  });
});
