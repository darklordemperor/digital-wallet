import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { Bank, TransferResponse, WalletSummary } from '../../core/models/wallet.models';
import { RecipientApiService } from '../../core/api/recipient-api.service';
import { ScheduledTransferApiService } from '../../core/api/scheduled-transfer-api.service';
import { WalletApiService } from '../../core/api/wallet-api.service';
import { TransferComponent } from './transfer.component';
import { signal } from '@angular/core';
import { WalletFacade } from '../../core/state/wallet';

describe('TransferComponent', () => {
  let keyCounter = 0;

  const banks: Bank[] = [
    {
      code: '004',
      shortName: 'KBANK',
      nameTh: 'ธนาคารกสิกรไทย',
      nameEn: 'Kasikornbank',
      color: '#138F2D',
      accountLengths: [10],
    },
    {
      code: '030',
      shortName: 'GSB',
      nameTh: 'ธนาคารออมสิน',
      nameEn: 'Government Savings Bank',
      color: '#EB198D',
      accountLengths: [12, 15],
    },
  ];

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
    recipientEmail: null,
    recipientName: 'Bob B***',
    recipientDisplay: 'KBANK xxx-x-x5678-x',
    amount: 250,
    balanceAfter: 750,
    note: 'Lunch',
    status: 'COMPLETED',
    createdAt: '2026-12-17T08:01:00Z',
  };

  let transferSpy: ReturnType<typeof vi.fn>;
  let requestOtpSpy: ReturnType<typeof vi.fn>;
  let recipients: {
    banks: ReturnType<typeof vi.fn>;
    lookup: ReturnType<typeof vi.fn>;
    listSaved: ReturnType<typeof vi.fn>;
    save: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    keyCounter = 0;
    transferSpy = vi.fn();
    requestOtpSpy = vi.fn(() =>
      of({
        method: 'EMAIL',
        challengeId: 'otp-1',
        maskedEmail: 'a***@example.com',
        reference: 'ABCD',
        expiresIn: 300,
      }),
    );
    recipients = {
      banks: vi.fn(() => of(banks)),
      lookup: vi.fn(() =>
        of({
          type: 'BANK_ACCOUNT',
          bankCode: '004',
          maskedValue: 'xxx-x-x5678-x',
          maskedName: 'Bob B***',
        }),
      ),
      listSaved: vi.fn(() => of([])),
      save: vi.fn(() => of({})),
    };

    await TestBed.configureTestingModule({
      imports: [TransferComponent],
      providers: [
        provideRouter([{ path: 'transfer/receipt/:id', component: TransferComponent }]),
        {
          provide: WalletApiService,
          useValue: {
            getMyWallet: () => of(mockWallet),
            getDailyLimit: () =>
              of({
                dailyLimit: 50000,
                customLimit: false,
                usedToday: 1000,
                remainingToday: 49000,
                resetsAt: '2026-12-18T17:00:00Z',
              }),
            transfer: transferSpy,
            requestTransferOtp: requestOtpSpy,
            mockMailbox: () =>
              of([
                {
                  id: 'm-1',
                  to: 'alice@example.com',
                  subject: 'Your transfer code (ref ABCD)',
                  body: 'Your Digital Wallet one-time code is 482913.',
                  sentAt: '2026-12-19T01:00:00Z',
                },
              ]),
            generateIdempotencyKey: (prefix: string) => `${prefix}-key-${++keyCounter}`,
          },
        },
        { provide: RecipientApiService, useValue: recipients },
        {
          provide: WalletFacade,
          useValue: {
            wallet: signal(mockWallet),
            loading: signal(false),
            error: signal(null),
            load: vi.fn(),
            moneyMoved: vi.fn(),
          },
        },
        // The embedded scheduled-transfers panel only needs an empty list here.
        { provide: ScheduledTransferApiService, useValue: { list: () => of([]) } },
      ],
    }).compileComponents();
  });

  /** Opens the bank dropdown and returns the option for {@code name}; click it to select. */
  function bankButton(root: HTMLElement, name: string): HTMLElement {
    if (!root.querySelector('[role="listbox"]')) {
      root.querySelector<HTMLButtonElement>('button[aria-haspopup="listbox"]')!.click();
      TestBed.tick();
    }
    const option = root.querySelector<HTMLElement>(`li[role="option"][aria-label="${name}"]`);
    if (!option) {
      throw new Error(`bank ${name} not found`);
    }
    return option;
  }

  function typeInto(root: HTMLElement, selector: string, value: string): void {
    const input = root.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  function fillKbankTransfer(root: HTMLElement): void {
    bankButton(root, 'Kasikornbank').click();
    typeInto(root, '#tx-recipient-value', '123-4-56789-0');
    typeInto(root, '#tx-amount', '250');
    typeInto(root, '#tx-note', 'Lunch');
  }

  it('shows the bank picker with icons and limits the counter to the bank length', () => {
    const fixture = TestBed.createComponent(TransferComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    const icon = bankButton(root, 'Government Savings Bank').querySelector('img');
    expect(icon?.getAttribute('src')).toBe('/banks/030.png');

    bankButton(root, 'Government Savings Bank').click();
    typeInto(root, '#tx-recipient-value', '1234567890123');
    fixture.detectChanges();
    // GSB accepts 12 or 15 digits: with 13 typed the next valid length is 15.
    expect(root.querySelector('[data-testid="tx-recipient-counter"]')?.textContent).toBe('13/15');
  });

  it('rejects an account number of the wrong length without calling the API', () => {
    const fixture = TestBed.createComponent(TransferComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    bankButton(root, 'Kasikornbank').click();
    typeInto(root, '#tx-recipient-value', '12345');
    typeInto(root, '#tx-amount', '10');
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(recipients.lookup).not.toHaveBeenCalled();
    expect(root.textContent).toContain('KBANK account numbers have 10 digits.');
  });

  it('looks up the masked recipient name before confirming', () => {
    const fixture = TestBed.createComponent(TransferComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    fillKbankTransfer(root);
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(recipients.lookup).toHaveBeenCalledWith({
      type: 'BANK_ACCOUNT',
      bankCode: '004',
      value: '1234567890',
    });
    expect(root.querySelector('[data-testid="recipient-name"]')?.textContent?.trim()).toBe(
      'Bob B***',
    );
  });

  it('reuses the idempotency key on retry and renews it after success', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(TransferComponent);
    const component = fixture.componentInstance;
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const initialKey = component.idempotencyKey();
    expect(initialKey).toBe('tx-key-1');

    fillKbankTransfer(root);
    const keyAfterEdit = component.idempotencyKey();
    expect(keyAfterEdit).not.toBe(initialKey);
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    const expectedRecipient = { type: 'BANK_ACCOUNT', bankCode: '004', value: '1234567890' };
    // First attempt fails -> retry must reuse the exact same key
    transferSpy.mockReturnValueOnce(
      throwError(
        () => new HttpErrorResponse({ status: 503, error: { detail: 'Temporary error' } }),
      ),
    );
    (component as unknown as { confirmTransfer: () => void }).confirmTransfer();
    expect(transferSpy).toHaveBeenCalledWith(expectedRecipient, 250, 'Lunch', keyAfterEdit);
    expect(component.idempotencyKey()).toBe(keyAfterEdit);

    // Retry succeeds -> same key sent, then key is renewed afterwards
    transferSpy.mockReturnValueOnce(of(mockTransferResponse));
    (component as unknown as { confirmTransfer: () => void }).confirmTransfer();
    fixture.detectChanges();
    expect(transferSpy).toHaveBeenLastCalledWith(expectedRecipient, 250, 'Lunch', keyAfterEdit);
    expect(component.idempotencyKey()).not.toBe(keyAfterEdit);
    expect(navigate).toHaveBeenCalledWith(['/transfer/receipt', 'tx-1']);
  });

  it('treats a dropped connection as "result unknown" and settles it with the same key', () => {
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(TransferComponent);
    const component = fixture.componentInstance;
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    fillKbankTransfer(root);
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
    const key = component.idempotencyKey();
    const confirm = () =>
      (component as unknown as { confirmTransfer: () => void }).confirmTransfer();

    transferSpy.mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 0 })));
    confirm();
    fixture.detectChanges();

    expect(root.textContent).toContain('could not confirm whether this transfer went through');
    expect(root.textContent).toContain('never be charged twice');
    expect(component.idempotencyKey()).toBe(key);

    transferSpy.mockReturnValueOnce(of(mockTransferResponse));
    confirm();
    expect(transferSpy).toHaveBeenLastCalledWith(
      { type: 'BANK_ACCOUNT', bankCode: '004', value: '1234567890' },
      250,
      'Lunch',
      key,
    );
  });

  it('asks for a one-time code when the server requires step-up, keeping the key', () => {
    const fixture = TestBed.createComponent(TransferComponent);
    const component = fixture.componentInstance;
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    fillKbankTransfer(root);
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
    const key = component.idempotencyKey();

    transferSpy.mockReturnValueOnce(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 403,
            error: { code: 'MFA_REQUIRED', detail: 'Enter the 6-digit code.' },
          }),
      ),
    );
    (component as unknown as { confirmTransfer: () => void }).confirmTransfer();
    fixture.detectChanges();
    expect(root.querySelector('#tx-otp')).not.toBeNull();

    typeInto(root, '#tx-otp', '123456');
    transferSpy.mockReturnValueOnce(of(mockTransferResponse));
    (component as unknown as { confirmTransfer: () => void }).confirmTransfer();

    expect(transferSpy).toHaveBeenLastCalledWith(
      { type: 'BANK_ACCOUNT', bankCode: '004', value: '1234567890' },
      250,
      'Lunch',
      key,
      '123456',
      null,
    );
  });

  it('sends an email code when clicking Confirm and opens the OTP modal', () => {
    const fixture = TestBed.createComponent(TransferComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    fillKbankTransfer(root);
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    // Confirm page shows Confirm button first without inline OTP box
    expect(root.querySelector('[data-testid="otp-box"]')).toBeNull();
    const openModalBtn = Array.from(root.querySelectorAll('button')).find(
      (b) => b.textContent?.trim() === 'Confirm',
    )!;
    openModalBtn.click();
    fixture.detectChanges();

    expect(requestOtpSpy).toHaveBeenCalledWith(
      { type: 'BANK_ACCOUNT', bankCode: '004', value: '1234567890' },
      250,
    );
    expect(root.querySelector('[data-testid="otp-box"]')?.textContent).toContain(
      'a***@example.com',
    );
    expect(root.querySelector('[data-testid="otp-email-banner"]')?.textContent).toContain('482913');
    const confirm = Array.from(root.querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Confirm & Send'),
    )!;
    expect(confirm.disabled).toBe(true);

    const viewMail = Array.from(root.querySelectorAll('button')).find(
      (b) => b.textContent?.trim() === 'View mock email',
    )!;
    viewMail.click();
    fixture.detectChanges();
    expect(root.querySelector('[data-testid="mock-email"]')?.textContent).toContain('482913');

    typeInto(root, '#tx-otp', '482913');
    fixture.detectChanges();
    expect(confirm.disabled).toBe(false);
    transferSpy.mockReturnValueOnce(of(mockTransferResponse));
    confirm.click();

    expect(transferSpy).toHaveBeenCalledWith(
      { type: 'BANK_ACCOUNT', bankCode: '004', value: '1234567890' },
      250,
      'Lunch',
      expect.any(String),
      '482913',
      'otp-1',
    );
  });

  describe('one-time code and pending transfer', () => {
    const recipient = { type: 'BANK_ACCOUNT', bankCode: '004', value: '1234567890' };

    function open(): { fixture: ComponentFixture<TransferComponent>; root: HTMLElement } {
      const fixture = TestBed.createComponent(TransferComponent);
      fixture.detectChanges();
      return { fixture, root: fixture.nativeElement as HTMLElement };
    }

    function review(fixture: ComponentFixture<TransferComponent>): void {
      const root = fixture.nativeElement as HTMLElement;
      fillKbankTransfer(root);
      root.querySelector('form')!.dispatchEvent(new Event('submit'));
      fixture.detectChanges();
    }

    function click(fixture: ComponentFixture<TransferComponent>, label: string): void {
      const found = Array.from(
        (fixture.nativeElement as HTMLElement).querySelectorAll('button'),
      ).find((b) => b.textContent?.trim() === label || b.getAttribute('aria-label') === label);
      if (!found) {
        throw new Error(`button "${label}" not found`);
      }
      found.click();
      fixture.detectChanges();
    }

    function rejectWith(code: string): void {
      transferSpy.mockReturnValueOnce(
        throwError(
          () =>
            new HttpErrorResponse({ status: 403, error: { code, detail: `Rejected: ${code}` } }),
        ),
      );
    }

    it('sends the money at once when no code is needed', () => {
      const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      requestOtpSpy.mockReturnValue(of({ method: 'NONE' }));
      transferSpy.mockReturnValue(of(mockTransferResponse));
      const { fixture, root } = open();
      review(fixture);

      click(fixture, 'Confirm');

      expect(transferSpy).toHaveBeenCalledTimes(1);
      expect(navigate).toHaveBeenCalledWith(['/transfer/receipt', 'tx-1']);
      expect(root.querySelector('#tx-otp')).toBeNull();
    });

    it('sends a new code and empties the field when the code has expired', () => {
      const { fixture, root } = open();
      review(fixture);
      click(fixture, 'Confirm');
      typeInto(root, '#tx-otp', '111111');
      fixture.detectChanges();
      rejectWith('OTP_EXPIRED');

      click(fixture, 'Confirm & Send');

      expect(requestOtpSpy).toHaveBeenCalledTimes(2);
      expect(root.querySelector<HTMLInputElement>('#tx-otp')!.value).toBe('');
      expect(root.textContent).toContain('Rejected: OTP_EXPIRED');
    });

    it('keeps the window open and empties the field after a wrong code', () => {
      const { fixture, root } = open();
      review(fixture);
      click(fixture, 'Confirm');
      typeInto(root, '#tx-otp', '111111');
      fixture.detectChanges();
      rejectWith('MFA_INVALID');

      click(fixture, 'Confirm & Send');

      expect(requestOtpSpy).toHaveBeenCalledTimes(1);
      expect(root.querySelector<HTMLInputElement>('#tx-otp')!.value).toBe('');
    });

    it('shows why a code could not be sent and leaves the window closed', () => {
      requestOtpSpy.mockReturnValue(
        throwError(
          () => new HttpErrorResponse({ status: 422, error: { detail: 'Daily limit exceeded.' } }),
        ),
      );
      const { fixture, root } = open();
      review(fixture);

      click(fixture, 'Confirm');

      expect(root.textContent).toContain('Daily limit exceeded.');
      expect(root.querySelector('#tx-otp')).toBeNull();
    });

    it('continues the same transfer with the same key after a visit to another page', () => {
      const first = open();
      review(first.fixture);
      click(first.fixture, 'Confirm');
      const key = first.fixture.componentInstance.idempotencyKey();
      first.fixture.destroy();

      const { fixture, root } = open();

      expect(fixture.componentInstance.idempotencyKey()).toBe(key);
      expect(root.querySelector('[data-testid="recipient-name"]')?.textContent).toContain('Bob');
      typeInto(root, '#tx-otp', '482913');
      fixture.detectChanges();
      transferSpy.mockReturnValue(of(mockTransferResponse));
      vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      click(fixture, 'Confirm & Send');
      expect(transferSpy).toHaveBeenCalledWith(recipient, 250, 'Lunch', key, '482913', 'otp-1');
      expect(requestOtpSpy).toHaveBeenCalledTimes(1);
    });

    it('fills the form from a saved recipient under a new key', () => {
      recipients.listSaved.mockReturnValue(
        of([
          {
            id: 's-1',
            type: 'BANK_ACCOUNT',
            bankCode: '004',
            value: '1234567890',
            nickname: 'Landlord',
            display: 'KBANK xxx-x-x7890-x',
          },
        ]),
      );
      const { fixture, root } = open();
      const key = fixture.componentInstance.idempotencyKey();

      Array.from(root.querySelectorAll('li button'))
        .find((b) => b.textContent?.includes('Landlord'))!
        .dispatchEvent(new Event('click'));
      fixture.detectChanges();

      expect(root.querySelector<HTMLInputElement>('#tx-recipient-value')!.value).toBe(
        '123-4-56789-0',
      );
      expect(fixture.componentInstance.idempotencyKey()).not.toBe(key);
    });
  });
});
