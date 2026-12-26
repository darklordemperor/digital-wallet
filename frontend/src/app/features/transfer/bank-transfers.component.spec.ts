import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { BankTransferApiService } from '../../core/api/bank-transfer-api.service';
import { WalletApiService } from '../../core/api/wallet-api.service';
import { BankTransfer } from '../../core/models/wallet.models';
import { WalletFacade } from '../../core/state/wallet';
import { BankTransfersComponent } from './bank-transfers.component';

const transfer = (status: BankTransfer['status']): BankTransfer => ({
  id: 'b-1',
  accountDisplay: 'Other Bank xxx-x-x6789-x',
  amount: 100,
  note: null,
  status,
  failureReason: null,
  createdAt: '2026-12-26T00:00:00Z',
  finishedAt: null,
});

const email = {
  id: 'm-1',
  to: 'a@example.com',
  subject: 'Your transfer code (ref REF1)',
  body: 'Your one-time code is 123456.',
  createdAt: '2026-12-26T00:00:00Z',
};

describe('BankTransfersComponent', () => {
  let api: Record<'list' | 'requestOtp' | 'create', ReturnType<typeof vi.fn>>;
  const moneyMoved = vi.fn();
  let fixture: ComponentFixture<BankTransfersComponent>;
  const page = () => fixture.nativeElement as HTMLElement;

  beforeEach(() => {
    vi.useFakeTimers();
    moneyMoved.mockReset();
    api = {
      list: vi.fn(() => of([])),
      requestOtp: vi.fn(() =>
        of({
          method: 'EMAIL',
          challengeId: 'c-1',
          maskedEmail: 'a***@example.com',
          reference: 'REF1',
          expiresIn: 300,
        }),
      ),
      create: vi.fn(() => of(transfer('PENDING'))),
    };
    TestBed.configureTestingModule({
      imports: [BankTransfersComponent],
      providers: [
        { provide: BankTransferApiService, useValue: api },
        {
          provide: WalletApiService,
          useValue: {
            mockMailbox: () => of([email]),
            generateIdempotencyKey: () => crypto.randomUUID(),
          },
        },
        { provide: WalletFacade, useValue: { moneyMoved } },
      ],
    });
    fixture = TestBed.createComponent(BankTransfersComponent);
    fixture.detectChanges();
  });

  afterEach(() => {
    fixture.destroy();
    vi.useRealTimers();
  });

  function type(id: string, value: string): void {
    const input = page().querySelector<HTMLInputElement>(`#${id}`)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function submit(): void {
    page().querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('asks for the code first, then sends and follows the transfer to its end', () => {
    type('bank-account', '1234567890');
    type('bank-amount', '100');
    submit();
    expect(api.requestOtp).toHaveBeenCalledWith('1234567890', 100);
    expect(api.create).not.toHaveBeenCalled();
    expect(page().textContent).toContain('REF1');

    api.list.mockReturnValue(of([transfer('PENDING')]));
    page().querySelector<HTMLElement>('app-otp-email-banner button.bg-sky-500')!.click();
    fixture.detectChanges();
    submit();
    expect(api.create).toHaveBeenCalledWith(
      {
        accountNumber: '1234567890',
        amount: 100,
        note: null,
        otp: '123456',
        otpChallengeId: 'c-1',
      },
      expect.any(String),
    );
    expect(page().textContent).toContain('On its way');

    api.list.mockReturnValue(of([transfer('REFUNDED')]));
    vi.advanceTimersByTime(3000);
    fixture.detectChanges();
    expect(page().textContent).toContain('Money returned');
    expect(moneyMoved).toHaveBeenCalledTimes(2);

    vi.advanceTimersByTime(10_000);
    expect(api.list).toHaveBeenCalledTimes(3);
  });

  it('tries again with the same key, and uses a new one for another amount', () => {
    api.create.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 0 })));
    type('bank-account', '1234567890');
    type('bank-amount', '100');
    submit();
    type('bank-otp', '123456');
    submit();
    expect(page().querySelector('[role=alert]')).not.toBeNull();
    submit();
    const keys = () => api.create.mock.calls.map((call) => call[1] as string);
    expect(keys()[1]).toBe(keys()[0]);

    type('bank-amount', '200');
    expect(page().querySelector('#bank-otp')).toBeNull();
    submit();
    type('bank-otp', '654321');
    submit();
    expect(keys()[2]).not.toBe(keys()[0]);
  });

  it('refuses an account number that does not have 10 digits', () => {
    type('bank-account', '12345');
    type('bank-amount', '100');
    submit();
    expect(api.requestOtp).not.toHaveBeenCalled();
  });
});
