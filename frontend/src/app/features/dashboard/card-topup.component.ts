import { problemOf } from '../../core/errors/http-error';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  output,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import {
  CardTopupIntentEntity,
  SavedCardEntity,
} from '../../domain/entities/card/card-topup.entity';
import { MockEmailEntity } from '../../domain/entities/mailbox/mock-email.entity';
import { waitForEmail } from '../../shared/mock-email/wait-for-email';
import { CardTopupFacade } from './data-access/card-topup.facade';
import { CardTopupSessionService } from './data-access/card-topup-session.service';
import { ToastService } from '../../core/errors/toast.service';
import {
  cardBrandIcon,
  detectCardBrand,
  formatCardNumber,
  formatExpiry,
} from './domain/card-brand';
import { Card3dsEmailBannerComponent } from './ui/card-3ds-email-banner.component';
import { Card3dsStepComponent } from './ui/card-3ds-step.component';
import { CardTopupResultComponent } from './ui/card-topup-result.component';
import { SavedCardsComponent } from './ui/saved-cards.component';

@Component({
  selector: 'app-card-topup',
  imports: [
    ReactiveFormsModule,
    SavedCardsComponent,
    Card3dsStepComponent,
    CardTopupResultComponent,
    Card3dsEmailBannerComponent,
  ],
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
          <app-card-3ds-step
            [intent]="active"
            [mail]="mail()"
            [submitting]="submitting()"
            [(otp)]="otp"
            (mailToggled)="toggleMail()"
            (verifyRequested)="verify3ds($event)"
            (startOver)="resetFlow()"
          />
        } @else {
          <app-card-topup-result [intent]="active" (startOver)="resetFlow()" />
        }
      } @else {
        <!-- Step 1: Saved Cards or New Card Form -->
        @if (savedCards().length > 0) {
          <app-saved-cards
            [cards]="savedCards()"
            [selectedId]="selectedSavedCardId()"
            (cardSelected)="selectSavedCard($event)"
            (cardRemoved)="removeSavedCard($event)"
          />
        }

        <form [formGroup]="form" (ngSubmit)="initiateTopup()" class="space-y-2.5" novalidate>
          @if (!selectedSavedCardId()) {
            <div class="flex flex-wrap items-center gap-1.5 text-[11px]">
              <span class="text-slate-500" i18n="@@card-topup.demo-card">Demo card:</span>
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
                <label
                  for="card-number"
                  class="text-xs font-medium text-slate-700"
                  i18n="@@card-topup.card-number"
                >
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
                <label
                  for="card-expiry"
                  class="block text-xs font-medium text-slate-700 mb-1"
                  i18n="@@card-topup.expiry-mm-yy"
                >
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
              <label
                for="card-holder"
                class="block text-xs font-medium text-slate-700 mb-1"
                i18n="@@card-topup.cardholder-name"
              >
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
              <label
                for="saved-card-cvv"
                class="block text-xs font-medium text-slate-700 mb-1"
                i18n="@@card-topup.security-code-cvv"
              >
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
            <label
              for="card-amount"
              class="block text-xs font-medium text-slate-700 mb-1"
              i18n="@@card-topup.amount-thb"
            >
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
                  i18n-placeholder="@@card-topup.card-nickname-optional-e-g-personal"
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
            @if (submitting()) {
              <ng-container i18n="@@card-topup.requesting-3ds">Requesting 3DS…</ng-container>
            } @else {
              <ng-container i18n="@@card-topup.continue-to-3ds-otp"
                >Continue to 3DS OTP</ng-container
              >
            }
          </button>
        </form>
      }
    </div>

    <!-- Simulated 3DS Email Push Notification Banner -->
    @if (emailBanner(); as banner) {
      <app-card-3ds-email-banner
        [banner]="banner"
        (dismissed)="emailBanner.set(null)"
        (codeUsed)="useOtpCode($event)"
      />
    }
  `,
})
export class CardTopupComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly data = inject(CardTopupFacade);
  private readonly toasts = inject(ToastService);
  private readonly cardTopupSession = inject(CardTopupSessionService);

  readonly completed = output<void>();

  protected readonly savedCards = signal<readonly SavedCardEntity[]>([]);
  protected readonly selectedSavedCardId = signal<string | null>(null);
  protected readonly cardNumberDigits = signal('');
  protected readonly expiryDigits = signal('');
  protected readonly saveCard = signal(false);
  protected readonly submitting = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly intent = signal<CardTopupIntentEntity | null>(null);
  protected readonly otp = signal('');
  protected readonly mail = signal<MockEmailEntity | null>(null);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly emailBanner = signal<MockEmailEntity | null>(null);

  protected readonly form = this.fb.group({
    cvv: this.fb.nonNullable.control('', [Validators.required, Validators.pattern(/^\d{3,4}$/)]),
    holderName: this.fb.nonNullable.control(''),
    amount: [null as number | null, [Validators.required, Validators.min(1)]],
    nickname: this.fb.nonNullable.control(''),
  });

  protected readonly cardNumberDisplay = computed(() => formatCardNumber(this.cardNumberDigits()));

  protected readonly expiryDisplay = computed(() => formatExpiry(this.expiryDigits()));

  protected readonly detectedBrand = computed(() => detectCardBrand(this.cardNumberDigits()));

  protected readonly cardBrandIcon = cardBrandIcon;

  ngOnInit(): void {
    this.loadSavedCards();
    const pending = this.cardTopupSession.get();
    if (pending) {
      this.intent.set(pending);
    }
  }

  protected loadSavedCards(): void {
    this.data.listSavedCards().subscribe({
      next: (cards) => this.savedCards.set(cards),
      error: (err: unknown) => this.toasts.reportUnlessGlobal(err, 'Could not load saved cards.'),
    });
  }

  protected selectSavedCard(cardId: string | null): void {
    this.selectedSavedCardId.set(cardId);
    this.error.set(null);
  }

  protected removeSavedCard(cardId: string): void {
    this.data.deleteSavedCard(cardId).subscribe({
      next: () => {
        if (this.selectedSavedCardId() === cardId) {
          this.selectedSavedCardId.set(null);
        }
        this.loadSavedCards();
      },
      error: (err: unknown) =>
        this.toasts.reportUnlessGlobal(err, 'Could not remove the saved card.'),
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
    let payload: Parameters<CardTopupFacade['createCardTopupIntent']>[0];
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
    const key = this.data.generateIdempotencyKey('card');
    this.data.createCardTopupIntent(payload, key).subscribe({
      next: (res) => {
        this.submitting.set(false);
        this.intent.set(res);
        this.cardTopupSession.save(res);
        this.otp.set('');
        this.mail.set(null);
        // Clear CVV immediately after initiation
        this.form.controls.cvv.setValue('');
        // Surface the 3DS OTP immediately in a floating push banner so the user doesn't need to leave
        this.onEmail(res.otpReference, (mail) => this.emailBanner.set(mail));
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
    this.onEmail(this.intent()?.otpReference, (mail) => this.mail.set(mail));
  }

  /** Emails arrive a moment after the request. Ignores one that comes when another code was requested since. */
  private onEmail(
    reference: string | null | undefined,
    use: (mail: MockEmailEntity) => void,
  ): void {
    if (!reference) {
      return;
    }
    waitForEmail(this.data, reference)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((mail) => {
        if (this.intent()?.otpReference === reference) {
          use(mail);
        }
      });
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
    this.data.verifyCardTopup3ds(active.intentId, this.otp().trim(), simulateDecline).subscribe({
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
  return problemOf(err)?.detail ?? null;
}
