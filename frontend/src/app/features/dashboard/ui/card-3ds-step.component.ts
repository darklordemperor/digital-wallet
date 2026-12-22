import { ChangeDetectionStrategy, Component, input, model, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CardTopupIntentEntity } from '../../../domain/entities/card/card-topup.entity';
import { MockEmailEntity } from '../../../domain/entities/mailbox/mock-email.entity';
import { extractOtpCode } from '../../../shared/mock-email/otp-code';
import { ThbCurrencyPipe } from '../../../shared/money/thb-currency.pipe';
import { cardBrandIcon } from '../domain/card-brand';

/** Step 2 of a card top-up: the 3-D Secure code from the (mock) issuing bank. */
@Component({
  selector: 'app-card-3ds-step',
  imports: [ThbCurrencyPipe, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let active = intent();
    <div class="rounded-xl border border-amber-200 bg-amber-50/90 p-3.5 space-y-2.5">
      <div class="flex items-center justify-between gap-2">
        <span class="text-xs font-semibold text-amber-900" i18n="@@card-topup.3ds-bank-verification"
          >3DS Bank Verification</span
        >
        <span
          class="px-2 py-0.5 rounded-full bg-amber-100 text-[11px] font-mono font-semibold text-amber-800"
        >
          PENDING_3DS
        </span>
      </div>
      <p class="text-xs text-amber-900 flex items-center gap-2">
        @if (cardBrandIcon(active.cardBrand); as brandSrc) {
          <img [src]="brandSrc" [alt]="active.cardBrand" class="h-5 w-8 rounded-xs shrink-0" />
        }
        <span>
          {{ active.cardBrand }} •••• {{ active.cardLast4 }} &bull;
          <span class="font-money font-semibold">{{ active.amount | thbCurrency }}</span>
        </span>
      </p>
      <p class="text-xs text-amber-800">
        <ng-container i18n="@@card-topup.3ds-code-sent-to">3DS code sent to</ng-container>
        <span class="font-semibold">{{ active.maskedEmail }}</span> (ref
        <span class="font-mono">{{ active.otpReference }}</span>).
      </p>

      <div>
        <label
          for="card-3ds-otp"
          class="block text-xs font-medium text-amber-900 mb-1"
          i18n="@@card-topup.6-digit-3ds-otp"
        >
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
          (click)="mailToggled.emit()"
          class="px-2.5 py-1 rounded-lg bg-white border border-amber-300 font-medium text-amber-900 hover:bg-amber-100/70 cursor-pointer"
        >
          @if (mail()) {
            <ng-container i18n="@@card-topup.hide-mock-email">Hide mock email</ng-container>
          } @else {
            <ng-container i18n="@@card-topup.view-mock-email">View mock email</ng-container>
          }
        </button>
        <a
          routerLink="/mailbox"
          class="font-medium text-blue-700 hover:underline"
          i18n="@@card-topup.open-mailbox"
        >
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
          (click)="verifyRequested.emit(false)"
          [disabled]="submitting() || !otp().trim()"
          class="flex-1 btn-wallet-primary rounded-xl py-2 px-3 text-xs font-semibold cursor-pointer disabled:opacity-50"
        >
          @if (submitting()) {
            <ng-container i18n="@@card-topup.verifying">Verifying…</ng-container>
          } @else {
            <ng-container i18n="@@card-topup.confirm-3ds-pay">Confirm 3DS & Pay</ng-container>
          }
        </button>
        <button
          type="button"
          (click)="verifyRequested.emit(true)"
          [disabled]="submitting()"
          class="rounded-xl border border-rose-200 bg-white py-2 px-3 text-xs font-medium text-rose-700 hover:bg-rose-50 cursor-pointer disabled:opacity-50"
          i18n="@@card-topup.simulate-decline"
        >
          Simulate Decline
        </button>
      </div>
      <button
        type="button"
        (click)="startOver.emit()"
        class="text-xs text-slate-500 hover:text-slate-800 hover:underline cursor-pointer"
        i18n="@@card-topup.cancel-start-over"
      >
        Cancel &amp; start over
      </button>
    </div>
  `,
})
export class Card3dsStepComponent {
  /** The PENDING_3DS intent being verified. */
  readonly intent = input.required<CardTopupIntentEntity>();
  readonly mail = input<MockEmailEntity | null>(null);
  readonly submitting = input(false);

  readonly otp = model('');

  readonly mailToggled = output<void>();
  /** true = simulate a decline from the issuing bank. */
  readonly verifyRequested = output<boolean>();
  readonly startOver = output<void>();

  protected readonly cardBrandIcon = cardBrandIcon;
  protected readonly extractOtpCode = extractOtpCode;
}
