import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  output,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  CardTopupIntentView,
  MockEmail,
  ProblemDetail,
  SavedCard,
} from '../../core/models/wallet.models';
import { WalletApiService } from '../../core/services/wallet-api.service';
import { CardTopupSessionService } from './card-topup-session.service';

@Component({
  selector: 'app-card-topup',
  imports: [ReactiveFormsModule, DecimalPipe, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="space-y-3">
      @if (error(); as err) {
        <div
          role="alert"
          class="rounded-xl bg-red-50 border border-red-200 px-3.5 py-2.5 text-xs text-red-700"
        >
          {{ err }}
        </div>
      }

      @if (intent(); as active) {
        @if (active.status === 'PENDING_3DS') {
          <!-- Step 2: 3DS Bank OTP Verification -->
          <div class="rounded-xl border border-amber-200 bg-amber-50/90 p-3.5 space-y-2.5">
            <div class="flex items-center justify-between gap-2">
              <span class="text-xs font-semibold text-amber-900">3DS Bank Verification</span>
              <span
                class="px-2 py-0.5 rounded-full bg-amber-100 text-[11px] font-mono font-semibold text-amber-800"
              >
                PENDING_3DS
              </span>
            </div>
            <p class="text-xs text-amber-900 flex items-center gap-2">
              @if (cardBrandIcon(active.cardBrand); as brandSrc) {
                <img
                  [src]="brandSrc"
                  [alt]="active.cardBrand"
                  class="h-5 w-8 rounded-xs shrink-0"
                />
              }
              <span>
                {{ active.cardBrand }} •••• {{ active.cardLast4 }} &bull;
                <span class="font-money font-semibold"
                  >{{ active.amount | number: '1.2-2' }} THB</span
                >
              </span>
            </p>
            <p class="text-xs text-amber-800">
              3DS code sent to <span class="font-semibold">{{ active.maskedEmail }}</span> (ref
              <span class="font-mono">{{ active.otpReference }}</span>).
            </p>

            <div>
              <label for="card-3ds-otp" class="block text-xs font-medium text-amber-900 mb-1">
                6-digit 3DS OTP
              </label>
              <input
                id="card-3ds-otp"
                type="text"
                inputmode="numeric"
                maxlength="6"
                placeholder="000000"
                [value]="otp()"
                (input)="otp.set($any($event.target).value)"
                class="font-money w-36 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm tracking-widest"
              />
            </div>

            <div class="flex flex-wrap items-center gap-2 text-xs">
              <button
                type="button"
                (click)="toggleMail()"
                class="px-2.5 py-1 rounded-lg bg-white border border-amber-300 font-medium text-amber-900 hover:bg-amber-100/70 cursor-pointer"
              >
                {{ mail() ? 'Hide mock email' : 'View mock email' }}
              </button>
              <a routerLink="/mailbox" class="font-medium text-blue-700 hover:underline">
                Open mailbox
              </a>
            </div>

            @if (mail(); as m) {
              <div
                class="rounded-lg border border-slate-200 bg-white p-2.5 text-xs text-slate-700 space-y-1"
                data-testid="card-3ds-email"
              >
                <div class="flex items-start justify-between gap-2">
                  <p class="font-semibold text-slate-900">{{ m.subject }}</p>
                  @if (extractOtpCode(m.body); as code) {
                    <button
                      type="button"
                      (click)="otp.set(code)"
                      class="shrink-0 px-2 py-0.5 rounded bg-sky-50 border border-sky-200 font-semibold text-blue-700 hover:bg-sky-100 cursor-pointer"
                    >
                      Use {{ code }}
                    </button>
                  }
                </div>
                <p class="whitespace-pre-line text-[11px] text-slate-600">{{ m.body }}</p>
              </div>
            }

            <div class="flex flex-wrap gap-2 pt-1">
              <button
                type="button"
                (click)="verify3ds(false)"
                [disabled]="submitting() || !otp().trim()"
                class="flex-1 btn-wallet-primary rounded-xl py-2 px-3 text-xs font-semibold cursor-pointer disabled:opacity-50"
              >
                {{ submitting() ? 'Verifying…' : 'Confirm 3DS & Pay' }}
              </button>
              <button
                type="button"
                (click)="verify3ds(true)"
                [disabled]="submitting()"
                class="rounded-xl border border-rose-200 bg-white py-2 px-3 text-xs font-medium text-rose-700 hover:bg-rose-50 cursor-pointer disabled:opacity-50"
              >
                Simulate Decline
              </button>
            </div>
            <button
              type="button"
              (click)="resetFlow()"
              class="text-xs text-slate-500 hover:text-slate-800 hover:underline cursor-pointer"
            >
              Cancel &amp; start over
            </button>
          </div>
        } @else if (active.status === 'SUCCEEDED') {
          <!-- Step 3a: Webhook Settled -->
          <div
            role="status"
            class="rounded-xl bg-emerald-50 border border-emerald-200 p-3.5 space-y-1.5 text-xs text-emerald-900"
          >
            <div class="flex items-center justify-between gap-2">
              <span class="font-semibold">Top-up credited via signed webhook</span>
              <span
                class="px-2 py-0.5 rounded-full bg-emerald-100 font-mono text-[11px] font-semibold"
              >
                SUCCEEDED
              </span>
            </div>
            <p class="flex items-center gap-2">
              @if (cardBrandIcon(active.cardBrand); as brandSrc) {
                <img
                  [src]="brandSrc"
                  [alt]="active.cardBrand"
                  class="h-5 w-8 rounded-xs shrink-0"
                />
              }
              <span>
                +{{ active.amount | number: '1.2-2' }} THB from {{ active.cardBrand }} ••••
                {{ active.cardLast4 }}
              </span>
            </p>
            @if (active.providerEventId) {
              <p class="font-mono text-[11px] text-emerald-700 truncate">
                Webhook: {{ active.providerEventId }}
              </p>
            }
            <button
              type="button"
              (click)="resetFlow()"
              class="mt-1 inline-block font-semibold text-emerald-800 hover:underline cursor-pointer"
            >
              Top up again
            </button>
          </div>
        } @else {
          <!-- Step 3b: Failed / Expired -->
          <div
            role="alert"
            class="rounded-xl bg-rose-50 border border-rose-200 p-3.5 space-y-1.5 text-xs text-rose-800"
          >
            <div class="flex items-center justify-between gap-2">
              <span class="font-semibold">Card top-up {{ active.status.toLowerCase() }}</span>
              <span
                class="px-2 py-0.5 rounded-full bg-rose-100 font-mono text-[11px] font-semibold"
              >
                {{ active.status }}
              </span>
            </div>
            <p>{{ active.failureReason ?? 'The issuing bank did not authorize this charge.' }}</p>
            <button
              type="button"
              (click)="resetFlow()"
              class="font-semibold text-rose-900 hover:underline cursor-pointer"
            >
              Try another card
            </button>
          </div>
        }
      } @else {
        <!-- Step 1: Saved Cards or New Card Form -->
        @if (savedCards().length > 0) {
          <div class="space-y-1.5">
            <p class="text-xs font-medium text-slate-600">Saved cards</p>
            <div class="flex flex-wrap gap-1.5">
              @for (card of savedCards(); track card.id) {
                <div
                  [class]="
                    selectedSavedCardId() === card.id
                      ? 'border-blue-500 bg-sky-50 text-blue-800'
                      : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
                  "
                  class="inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1 text-xs transition-colors"
                >
                  <button
                    type="button"
                    (click)="selectSavedCard(card.id)"
                    class="flex items-center gap-1.5 cursor-pointer"
                  >
                    @if (cardBrandIcon(card.brand); as brandSrc) {
                      <img
                        [src]="brandSrc"
                        [alt]="card.brand"
                        class="h-4 w-6.5 rounded-xs shrink-0"
                      />
                    }
                    <span class="font-mono">•••• {{ card.last4 }}</span>
                    @if (card.nickname) {
                      <span class="text-slate-500">({{ card.nickname }})</span>
                    }
                  </button>
                  <button
                    type="button"
                    (click)="removeSavedCard(card.id)"
                    aria-label="Remove saved card"
                    class="text-slate-400 hover:text-rose-600 cursor-pointer ml-0.5"
                  >
                    ✕
                  </button>
                </div>
              }
              @if (selectedSavedCardId()) {
                <button
                  type="button"
                  (click)="selectSavedCard(null)"
                  class="rounded-lg border border-dashed border-slate-300 px-2.5 py-1 text-xs text-slate-600 hover:bg-slate-50 cursor-pointer"
                >
                  + New card
                </button>
              }
            </div>
          </div>
        }

        <form [formGroup]="form" (ngSubmit)="initiateTopup()" class="space-y-2.5" novalidate>
          @if (!selectedSavedCardId()) {
            <div class="flex flex-wrap items-center gap-1.5 text-[11px]">
              <span class="text-slate-500">Demo card:</span>
              <button
                type="button"
                (click)="fillTestCard('visa')"
                class="inline-flex items-center gap-1.5 px-2 py-0.5 rounded-md bg-slate-100 hover:bg-slate-200 text-slate-700 font-medium cursor-pointer"
              >
                <img src="/cards/visa.svg" alt="VISA" class="h-3.5 w-5.5 rounded-xs" />
                <span>4242</span>
              </button>
              <button
                type="button"
                (click)="fillTestCard('mc')"
                class="inline-flex items-center gap-1.5 px-2 py-0.5 rounded-md bg-slate-100 hover:bg-slate-200 text-slate-700 font-medium cursor-pointer"
              >
                <img src="/cards/mastercard.svg" alt="Mastercard" class="h-3.5 w-5.5 rounded-xs" />
                <span>4444</span>
              </button>
            </div>

            <div>
              <div class="flex items-center justify-between mb-1">
                <label for="card-number" class="text-xs font-medium text-slate-700">
                  Card number
                </label>
                @if (detectedBrand(); as brand) {
                  @if (cardBrandIcon(brand); as brandSrc) {
                    <img [src]="brandSrc" [alt]="brand" class="h-4.5 w-7 rounded-xs" />
                  }
                }
              </div>
              <input
                id="card-number"
                type="text"
                inputmode="numeric"
                autocomplete="cc-number"
                placeholder="4242 4242 4242 4242"
                [value]="cardNumberDisplay()"
                (input)="onCardNumberInput($event)"
                class="font-money w-full rounded-xl border border-slate-300 px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
            </div>

            <div class="grid grid-cols-2 gap-2.5">
              <div>
                <label for="card-expiry" class="block text-xs font-medium text-slate-700 mb-1">
                  Expiry (MM/YY)
                </label>
                <input
                  id="card-expiry"
                  type="text"
                  inputmode="numeric"
                  autocomplete="cc-exp"
                  placeholder="12/30"
                  [value]="expiryDisplay()"
                  (input)="onExpiryInput($event)"
                  class="font-money w-full rounded-xl border border-slate-300 px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500"
                />
              </div>
              <div>
                <label for="card-cvv" class="block text-xs font-medium text-slate-700 mb-1">
                  CVV
                </label>
                <input
                  id="card-cvv"
                  type="password"
                  inputmode="numeric"
                  maxlength="4"
                  placeholder="123"
                  formControlName="cvv"
                  class="font-money w-full rounded-xl border border-slate-300 px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500"
                />
              </div>
            </div>

            <div>
              <label for="card-holder" class="block text-xs font-medium text-slate-700 mb-1">
                Cardholder name
              </label>
              <input
                id="card-holder"
                type="text"
                maxlength="120"
                placeholder="ALICE SOMCHAI"
                formControlName="holderName"
                class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
            </div>
          } @else {
            <div>
              <label for="saved-card-cvv" class="block text-xs font-medium text-slate-700 mb-1">
                Security code (CVV)
              </label>
              <input
                id="saved-card-cvv"
                type="password"
                inputmode="numeric"
                maxlength="4"
                placeholder="123"
                formControlName="cvv"
                class="font-money w-28 rounded-xl border border-slate-300 px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
            </div>
          }

          <div>
            <label for="card-amount" class="block text-xs font-medium text-slate-700 mb-1">
              Amount (THB)
            </label>
            <input
              id="card-amount"
              type="number"
              step="0.01"
              min="1"
              placeholder="0.00"
              formControlName="amount"
              class="font-money w-full rounded-xl border border-slate-300 px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
          </div>

          @if (!selectedSavedCardId()) {
            <div class="space-y-1.5">
              <label class="flex items-center gap-2 text-xs text-slate-700 cursor-pointer">
                <input
                  type="checkbox"
                  [checked]="saveCard()"
                  (change)="saveCard.set($any($event.target).checked)"
                />
                Save card for future top-ups (masked only)
              </label>
              @if (saveCard()) {
                <input
                  type="text"
                  maxlength="60"
                  placeholder="Card nickname (optional, e.g. Personal Visa)"
                  formControlName="nickname"
                  class="w-full rounded-xl border border-slate-300 px-3 py-1.5 text-xs text-slate-900 placeholder:text-slate-400"
                />
              }
            </div>
          }

          <button
            type="submit"
            [disabled]="submitting()"
            class="w-full btn-wallet-primary rounded-xl py-2.5 px-4 text-sm font-semibold min-h-11 cursor-pointer disabled:opacity-50"
          >
            {{ submitting() ? 'Requesting 3DS…' : 'Continue to 3DS OTP' }}
          </button>
        </form>
      }
    </div>

    <!-- Simulated 3DS Email Push Notification Banner -->
    @if (emailBanner(); as banner) {
      <div
        role="status"
        aria-live="polite"
        data-testid="card-3ds-email-banner"
        class="fixed top-4 right-4 z-60 max-w-sm w-[calc(100%-2rem)] rounded-2xl bg-slate-900 text-white shadow-2xl border border-slate-700 p-4 space-y-2"
      >
        <div class="flex items-start justify-between gap-2">
          <div class="min-w-0">
            <p class="text-[11px] font-semibold uppercase tracking-wider text-sky-300">
              Mock 3DS Email Received
            </p>
            <p class="text-sm font-semibold truncate mt-0.5">{{ banner.subject }}</p>
          </div>
          <button
            type="button"
            (click)="emailBanner.set(null)"
            aria-label="Dismiss 3DS email banner"
            class="text-slate-400 hover:text-white text-xs px-1 cursor-pointer"
          >
            ✕
          </button>
        </div>
        @if (extractOtpCode(banner.body); as bannerCode) {
          <div class="flex items-center justify-between gap-3 rounded-xl bg-slate-800 px-3 py-2">
            <div>
              <p class="text-[11px] text-slate-400">3DS one-time code</p>
              <p class="font-money text-lg font-bold tracking-widest text-sky-300">
                {{ bannerCode }}
              </p>
            </div>
            <button
              type="button"
              (click)="useOtpCode(bannerCode)"
              class="px-3 py-1.5 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 text-xs font-bold cursor-pointer"
            >
              Fill code
            </button>
          </div>
        }
      </div>
    }
  `,
})
export class CardTopupComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(WalletApiService);
  private readonly cardTopupSession = inject(CardTopupSessionService);

  readonly completed = output<void>();

  protected readonly savedCards = signal<SavedCard[]>([]);
  protected readonly selectedSavedCardId = signal<string | null>(null);
  protected readonly cardNumberDigits = signal('');
  protected readonly expiryDigits = signal('');
  protected readonly saveCard = signal(false);
  protected readonly submitting = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly intent = signal<CardTopupIntentView | null>(null);
  protected readonly otp = signal('');
  protected readonly mail = signal<MockEmail | null>(null);
  protected readonly emailBanner = signal<MockEmail | null>(null);

  protected readonly form = this.fb.group({
    cvv: this.fb.nonNullable.control('', [Validators.required, Validators.pattern(/^\d{3,4}$/)]),
    holderName: this.fb.nonNullable.control(''),
    amount: [null as number | null, [Validators.required, Validators.min(1)]],
    nickname: this.fb.nonNullable.control(''),
  });

  protected readonly cardNumberDisplay = computed(() =>
    this.cardNumberDigits()
      .replace(/(\d{4})(?=\d)/g, '$1 ')
      .trim(),
  );

  protected readonly expiryDisplay = computed(() => {
    const d = this.expiryDigits();
    return d.length > 2 ? `${d.slice(0, 2)}/${d.slice(2)}` : d;
  });

  protected readonly detectedBrand = computed(() => {
    const d = this.cardNumberDigits();
    if (d.startsWith('4')) {
      return 'VISA';
    }
    if (/^(5[1-5]|222[1-9]|22[3-9]|2[3-6]|27[01]|2720)/.test(d)) {
      return 'MASTERCARD';
    }
    if (/^35(2[89]|[3-8])/.test(d)) {
      return 'JCB';
    }
    return null;
  });

  ngOnInit(): void {
    this.loadSavedCards();
    const pending = this.cardTopupSession.get();
    if (pending) {
      this.intent.set(pending);
    }
  }

  protected cardBrandIcon(brand: string | null | undefined): string | null {
    switch (brand?.toUpperCase()) {
      case 'VISA':
        return '/cards/visa.svg';
      case 'MASTERCARD':
        return '/cards/mastercard.svg';
      case 'JCB':
        return '/cards/jcb.svg';
      default:
        return null;
    }
  }

  protected loadSavedCards(): void {
    this.api.listSavedCards().subscribe({
      next: (cards) => this.savedCards.set(cards),
      error: () => undefined,
    });
  }

  protected selectSavedCard(cardId: string | null): void {
    this.selectedSavedCardId.set(cardId);
    this.error.set(null);
  }

  protected removeSavedCard(cardId: string): void {
    this.api.deleteSavedCard(cardId).subscribe({
      next: () => {
        if (this.selectedSavedCardId() === cardId) {
          this.selectedSavedCardId.set(null);
        }
        this.loadSavedCards();
      },
    });
  }

  protected fillTestCard(kind: 'visa' | 'mc'): void {
    this.cardNumberDigits.set(kind === 'visa' ? '4242424242424242' : '5555555555554444');
    this.expiryDigits.set('1230');
    this.form.patchValue({
      cvv: kind === 'visa' ? '123' : '456',
      holderName: 'ALICE SOMCHAI',
      amount: this.form.controls.amount.value ?? 500,
    });
    this.error.set(null);
  }

  protected onCardNumberInput(event: Event): void {
    const input = event.target as HTMLInputElement;
    const digits = input.value.replace(/\D/g, '').slice(0, 16);
    this.cardNumberDigits.set(digits);
    const formatted = digits.replace(/(\d{4})(?=\d)/g, '$1 ').trim();
    if (input.value !== formatted) {
      input.value = formatted;
    }
  }

  protected onExpiryInput(event: Event): void {
    const input = event.target as HTMLInputElement;
    const digits = input.value.replace(/\D/g, '').slice(0, 4);
    this.expiryDigits.set(digits);
    const formatted = digits.length > 2 ? `${digits.slice(0, 2)}/${digits.slice(2)}` : digits;
    if (input.value !== formatted) {
      input.value = formatted;
    }
  }

  protected initiateTopup(): void {
    const amount = Number(this.form.controls.amount.value);
    const cvv = this.form.controls.cvv.value.trim();
    if (!Number.isFinite(amount) || amount < 1) {
      this.error.set('Enter a top-up amount of at least 1.00 THB.');
      return;
    }
    if (!/^\d{3,4}$/.test(cvv)) {
      this.error.set('Enter a valid 3 or 4 digit CVV.');
      return;
    }

    const savedCardId = this.selectedSavedCardId();
    let payload: Parameters<WalletApiService['createCardTopupIntent']>[0];
    if (savedCardId) {
      payload = { savedCardId, cvv, amount };
    } else {
      const digits = this.cardNumberDigits();
      const exp = this.expiryDigits();
      if (digits.length < 13 || exp.length !== 4) {
        this.error.set('Enter a valid card number and MM/YY expiry.');
        return;
      }
      payload = {
        cardNumber: digits,
        expMonth: Number(exp.slice(0, 2)),
        expYear: 2000 + Number(exp.slice(2, 4)),
        cvv,
        holderName: this.form.controls.holderName.value.trim(),
        amount,
        saveCard: this.saveCard(),
        nickname: this.form.controls.nickname.value.trim() || undefined,
      };
    }

    this.submitting.set(true);
    this.error.set(null);
    const key = this.api.generateIdempotencyKey('card');
    this.api.createCardTopupIntent(payload, key).subscribe({
      next: (res) => {
        this.submitting.set(false);
        this.intent.set(res);
        this.cardTopupSession.save(res);
        this.otp.set('');
        this.mail.set(null);
        // Clear CVV immediately after initiation
        this.form.controls.cvv.setValue('');
        // Surface the 3DS OTP immediately in a floating push banner so the user doesn't need to leave
        this.api.mockMailbox(1).subscribe({
          next: (mails) => {
            if (mails[0]) {
              this.emailBanner.set(mails[0]);
            }
          },
          error: () => undefined,
        });
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        this.error.set(problemDetail(err) ?? 'Could not start card top-up. Check card details.');
      },
    });
  }

  protected toggleMail(): void {
    if (this.mail()) {
      this.mail.set(null);
      return;
    }
    this.api.mockMailbox(1).subscribe({ next: (mails) => this.mail.set(mails[0] ?? null) });
  }

  protected extractOtpCode(body: string): string | null {
    return /one-time code is (\d{6})/.exec(body)?.[1] ?? null;
  }

  protected useOtpCode(code: string): void {
    this.otp.set(code);
    this.emailBanner.set(null);
  }

  protected verify3ds(simulateDecline: boolean): void {
    const active = this.intent();
    if (!active) {
      return;
    }
    this.submitting.set(true);
    this.error.set(null);
    this.api.verifyCardTopup3ds(active.intentId, this.otp().trim(), simulateDecline).subscribe({
      next: (updated) => {
        this.submitting.set(false);
        this.intent.set(updated);
        this.emailBanner.set(null);
        this.cardTopupSession.clear();
        if (updated.status === 'SUCCEEDED') {
          this.loadSavedCards();
          this.completed.emit();
        }
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        this.error.set(problemDetail(err) ?? '3DS verification failed.');
      },
    });
  }

  protected resetFlow(): void {
    this.cardTopupSession.clear();
    this.intent.set(null);
    this.otp.set('');
    this.mail.set(null);
    this.emailBanner.set(null);
    this.error.set(null);
  }
}

function problemDetail(err: unknown): string | null {
  return err instanceof HttpErrorResponse
    ? ((err.error as ProblemDetail | null)?.detail ?? null)
    : null;
}
