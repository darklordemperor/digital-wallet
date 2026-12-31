import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { ToastService } from '../../core/errors/toast.service';
import { WalletApiService } from '../../core/api/wallet-api.service';
import { CardTopupIntentView, SavedCard } from '../../core/models/wallet.models';
import { CardTopupComponent } from './card-topup.component';

describe('CardTopupComponent', () => {
  const intent: CardTopupIntentView = {
    intentId: 'i-1',
    status: 'PENDING_3DS',
    amount: 500,
    cardBrand: 'VISA',
    cardLast4: '4242',
    expMonth: 12,
    expYear: 2030,
    holderName: 'ALICE SOMCHAI',
    otpReference: 'ABCD',
    maskedEmail: 'a***@example.com',
    expiresAt: '2999-01-01T00:00:00Z',
    providerEventId: null,
    failureReason: null,
    topupId: null,
    balanceAfter: null,
  };
  const savedCard: SavedCard = {
    id: 'c-1',
    userId: 'u-1',
    cardToken: 'tok_1',
    brand: 'VISA',
    last4: '4242',
    expMonth: 12,
    expYear: 2030,
    holderName: 'ALICE SOMCHAI',
    nickname: 'My Visa',
    createdAt: '2026-12-01T00:00:00Z',
  };
  const mail = {
    id: 'm-1',
    to: 'alice@example.com',
    subject: '3DS verification code (ref ABCD)',
    body: 'Your card issuer 3DS one-time code is 482913.',
    sentAt: '2026-12-19T01:00:00Z',
  };

  let api: {
    listSavedCards: ReturnType<typeof vi.fn>;
    deleteSavedCard: ReturnType<typeof vi.fn>;
    createCardTopupIntent: ReturnType<typeof vi.fn>;
    verifyCardTopup3ds: ReturnType<typeof vi.fn>;
    mockMailbox: ReturnType<typeof vi.fn>;
    generateIdempotencyKey: ReturnType<typeof vi.fn>;
  };
  let fixture: ComponentFixture<CardTopupComponent>;
  let root: HTMLElement;
  const completed = vi.fn();

  beforeEach(() => {
    completed.mockReset();
    api = {
      listSavedCards: vi.fn(() => of([])),
      deleteSavedCard: vi.fn(() => of(undefined)),
      createCardTopupIntent: vi.fn(() => of(intent)),
      verifyCardTopup3ds: vi.fn(() => of({ ...intent, status: 'SUCCEEDED', balanceAfter: 1500 })),
      mockMailbox: vi.fn(() => of([mail])),
      generateIdempotencyKey: vi.fn((prefix: string) => `${prefix}-key`),
    };
    TestBed.configureTestingModule({
      imports: [CardTopupComponent],
      providers: [provideRouter([]), { provide: WalletApiService, useValue: api }],
    });
  });

  function open(): void {
    fixture = TestBed.createComponent(CardTopupComponent);
    fixture.componentInstance.completed.subscribe(completed);
    root = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  }

  function type(selector: string, value: string): void {
    const input = root.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function click(label: string): void {
    const button = Array.from(root.querySelectorAll('button')).find(
      (b) => b.textContent?.trim() === label || b.getAttribute('aria-label') === label,
    );
    if (!button) {
      throw new Error(`button "${label}" not found`);
    }
    button.click();
    fixture.detectChanges();
  }

  function submit(): void {
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  function fillNewCard(): void {
    type('#card-number', '4242424242424242');
    type('#card-expiry', '1230');
    type('#card-cvv', '123');
    type('#card-holder', ' ALICE SOMCHAI ');
    type('#card-amount', '500');
  }

  function alertText(): string | undefined {
    return root.querySelector('[role="alert"]')?.textContent?.trim();
  }

  it('formats the card number and the expiry while typing', () => {
    open();

    type('#card-number', '4242-4242abcd42424242999');
    type('#card-expiry', '12309');

    expect(root.querySelector<HTMLInputElement>('#card-number')!.value).toBe('4242 4242 4242 4242');
    expect(root.querySelector<HTMLInputElement>('#card-expiry')!.value).toBe('12/30');
  });

  it.each([
    ['#card-amount', '0', 'Enter a top-up amount of at least 1.00 THB.'],
    ['#card-cvv', '12', 'Enter a valid 3 or 4 digit CVV.'],
    ['#card-number', '4242', 'Enter a valid card number and MM/YY expiry.'],
    ['#card-expiry', '12', 'Enter a valid card number and MM/YY expiry.'],
  ])('sends nothing when %s is "%s"', (field, value, message) => {
    open();
    fillNewCard();
    type(field, value);

    submit();

    expect(alertText()).toBe(message);
    expect(api.createCardTopupIntent).not.toHaveBeenCalled();
  });

  it('starts a top-up with a new card and offers the code from the email', () => {
    open();
    fillNewCard();

    submit();

    expect(api.createCardTopupIntent).toHaveBeenCalledWith(
      {
        cardNumber: '4242424242424242',
        expMonth: 12,
        expYear: 2030,
        cvv: '123',
        holderName: 'ALICE SOMCHAI',
        amount: 500,
        saveCard: false,
        nickname: undefined,
      },
      expect.stringMatching(/^card-/),
    );
    click('Fill code');
    expect(root.querySelector<HTMLInputElement>('#card-3ds-otp')!.value).toBe('482913');
    expect(root.querySelector('[data-testid="card-3ds-email-banner"]')).toBeNull();
  });

  it('forgets the CVV once the top-up has started', () => {
    open();
    fillNewCard();
    submit();

    click('Cancel & start over');

    expect(root.querySelector<HTMLInputElement>('#card-cvv')!.value).toBe('');
  });

  it('sends only the id and the CVV of a saved card', () => {
    api.listSavedCards.mockReturnValue(of([savedCard]));
    open();
    root.querySelector<HTMLButtonElement>('app-saved-cards button')!.click();
    fixture.detectChanges();
    type('#saved-card-cvv', '123');
    type('#card-amount', '500');

    submit();

    expect(api.createCardTopupIntent).toHaveBeenCalledWith(
      { savedCardId: 'c-1', cvv: '123', amount: 500 },
      expect.any(String),
    );
  });

  it('says so and keeps the card when it could not be removed', () => {
    api.listSavedCards.mockReturnValueOnce(of([savedCard]));
    api.deleteSavedCard.mockReturnValueOnce(
      throwError(() => new HttpErrorResponse({ status: 409 })),
    );
    open();

    click('Remove saved card');

    const messages = TestBed.inject(ToastService)
      .toasts()
      .map((toast) => toast.message);
    expect(messages).toEqual(['Could not remove the saved card.']);
    expect(root.querySelector('app-saved-cards')).not.toBeNull();
  });

  it('goes back to the new card form when the selected card is removed', () => {
    api.listSavedCards.mockReturnValueOnce(of([savedCard]));
    open();
    root.querySelector<HTMLButtonElement>('app-saved-cards button')!.click();
    fixture.detectChanges();

    click('Remove saved card');

    expect(api.deleteSavedCard).toHaveBeenCalledWith('c-1');
    expect(root.querySelector('app-saved-cards')).toBeNull();
    expect(root.querySelector('#card-number')).not.toBeNull();
  });

  it('shows why a card was refused and keeps the form', () => {
    api.createCardTopupIntent.mockReturnValue(
      throwError(
        () => new HttpErrorResponse({ status: 400, error: { detail: 'Card has expired.' } }),
      ),
    );
    open();
    fillNewCard();

    submit();

    expect(alertText()).toBe('Card has expired.');
    expect(root.querySelector<HTMLInputElement>('#card-number')!.value).toBe('4242 4242 4242 4242');
  });

  it('reports a completed top-up once and reloads the saved cards', () => {
    const answer = new Subject<CardTopupIntentView>();
    api.verifyCardTopup3ds.mockReturnValue(answer);
    open();
    fillNewCard();
    submit();
    type('#card-3ds-otp', ' 482913 ');

    click('Confirm 3DS & Pay');
    expect(completed).not.toHaveBeenCalled();
    answer.next({ ...intent, status: 'SUCCEEDED' });
    fixture.detectChanges();

    expect(api.verifyCardTopup3ds).toHaveBeenCalledWith('i-1', '482913', false);
    expect(completed).toHaveBeenCalledTimes(1);
    expect(api.listSavedCards).toHaveBeenCalledTimes(2);
    expect(root.textContent).toContain('SUCCEEDED');
  });

  it('shows a declined card without reporting a top-up', () => {
    api.verifyCardTopup3ds.mockReturnValue(
      of({ ...intent, status: 'FAILED', failureReason: 'Card declined.' }),
    );
    open();
    fillNewCard();
    submit();

    click('Simulate Decline');

    expect(api.verifyCardTopup3ds).toHaveBeenCalledWith('i-1', '', true);
    expect(alertText()).toContain('Card declined.');
    expect(completed).not.toHaveBeenCalled();
  });

  it('keeps the top-up open after a wrong code', () => {
    api.verifyCardTopup3ds.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 401,
            error: { code: 'OTP_INVALID', detail: 'Invalid 3DS verification code.' },
          }),
      ),
    );
    open();
    fillNewCard();
    submit();
    type('#card-3ds-otp', '000000');

    click('Confirm 3DS & Pay');

    expect(alertText()).toBe('Invalid 3DS verification code.');
    expect(root.querySelector('#card-3ds-otp')).not.toBeNull();
  });

  it('continues a waiting top-up after a visit to another page', () => {
    open();
    fillNewCard();
    submit();
    fixture.destroy();

    open();

    expect(root.querySelector('#card-3ds-otp')).not.toBeNull();
    expect(api.createCardTopupIntent).toHaveBeenCalledTimes(1);
  });
});
