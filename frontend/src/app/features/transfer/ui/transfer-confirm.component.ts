import { ChangeDetectionStrategy, Component, input, model, output } from '@angular/core';
import {
  BankEntity,
  RecipientPreviewEntity,
} from '../../../domain/entities/recipient/recipient.entity';
import { UserProfileEntity } from '../../../domain/entities/account/account.entity';
import { ThbCurrencyPipe } from '../../../shared/money/thb-currency.pipe';
import { recipientIcon } from '../../../shared/recipient/recipient-icon';
import { initials } from '../domain/initials';

/** Step 2 of a transfer: sender, recipient and amount to check before asking for the code. */
@Component({
  selector: 'app-transfer-confirm',
  imports: [ThbCurrencyPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let p = preview();
    <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 sm:p-8 space-y-5">
      <div class="space-y-2">
        <button
          type="button"
          (click)="back.emit()"
          [disabled]="submitting()"
          class="inline-flex items-center gap-1.5 px-2.5 py-1.5 -ml-2.5 rounded-lg text-sm font-medium text-slate-600 hover:text-slate-900 hover:bg-slate-100 transition-colors cursor-pointer disabled:opacity-50"
        >
          <svg
            viewBox="0 0 24 24"
            class="h-4 w-4"
            fill="none"
            stroke="currentColor"
            stroke-width="2.2"
            aria-hidden="true"
          >
            <path stroke-linecap="round" stroke-linejoin="round" d="M15.75 19.5 8.25 12l7.5-7.5" />
          </svg>
          <span i18n="@@transfer.back">Back</span>
        </button>
        <div>
          <h2 class="text-lg font-bold text-slate-900" i18n="@@transfer.confirmTitle">
            Confirm Transfer Details
          </h2>
          <p
            class="text-sm text-slate-600"
            i18n="@@transfer.verify-sender-recipient-and-amount-before"
          >
            Verify sender, recipient, and amount before confirming.
          </p>
        </div>
      </div>

      @if (errorMessage(); as error) {
        <div
          role="alert"
          class="rounded-xl bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-700"
        >
          {{ error }}
        </div>
      }

      <!-- From -> To Profile & Bank Cards -->
      <div class="space-y-2.5">
        <!-- Sender -->
        <div
          class="flex items-center gap-3.5 rounded-xl border border-slate-200 bg-slate-50/70 p-4"
        >
          @if (senderProfile()?.avatarUrl; as senderAvatar) {
            <img
              [src]="senderAvatar"
              alt="Your profile"
              class="h-11 w-11 rounded-full object-cover border border-slate-200 shrink-0"
            />
          } @else {
            <div
              class="h-11 w-11 rounded-full bg-wallet-hero text-white font-bold text-sm flex items-center justify-center shrink-0"
              aria-hidden="true"
            >
              {{ initials(senderProfile()?.fullName ?? walletFullName() ?? 'U') }}
            </div>
          }
          <div class="min-w-0">
            <p
              class="text-[11px] font-semibold uppercase tracking-wider text-slate-500"
              i18n="@@transfer.from"
            >
              From
            </p>
            <p class="font-semibold text-slate-900 truncate">
              {{ senderProfile()?.fullName ?? walletFullName() ?? 'My Wallet' }}
            </p>
            @if (senderProfile()?.nickname; as nick) {
              <p class="text-xs text-slate-500 truncate">{{ nick }} &bull; Digital Wallet</p>
            } @else {
              <p class="text-xs text-slate-500" i18n="@@transfer.digital-wallet-thb">
                Digital Wallet (THB)
              </p>
            }
          </div>
        </div>

        <div class="flex justify-center text-slate-400" aria-hidden="true">
          <svg
            viewBox="0 0 24 24"
            class="h-5 w-5"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
          >
            <path stroke-linecap="round" stroke-linejoin="round" d="M12 5v14m0 0-5-5m5 5 5-5" />
          </svg>
        </div>

        <!-- Recipient -->
        <div class="flex items-center gap-3.5 rounded-xl border border-blue-200 bg-sky-50/40 p-4">
          <div class="relative shrink-0">
            @if (p.avatarUrl) {
              <img
                [src]="p.avatarUrl"
                alt="Recipient profile"
                class="h-11 w-11 rounded-full object-cover border border-slate-200"
              />
            } @else {
              <div
                class="h-11 w-11 rounded-full bg-slate-700 text-white font-bold text-sm flex items-center justify-center"
                aria-hidden="true"
              >
                {{ initials(p.maskedName) }}
              </div>
            }
            <img
              [src]="icon(p.type, p.bankCode)"
              alt=""
              width="20"
              height="20"
              class="h-5 w-5 rounded-full ring-2 ring-white absolute -bottom-1 -right-1 bg-white"
            />
          </div>
          <div class="min-w-0">
            <p
              class="text-[11px] font-semibold uppercase tracking-wider text-blue-700"
              i18n="@@transfer.to"
            >
              To
            </p>
            <p class="font-semibold text-slate-900 truncate" data-testid="recipient-name">
              {{ p.maskedName }}
            </p>
            <p class="text-sm text-slate-600 font-money truncate">
              {{ bankName(p.bankCode) }} {{ p.maskedValue }}
            </p>
          </div>
        </div>
      </div>

      <dl class="bg-slate-50 rounded-xl p-4 space-y-3 text-sm">
        <div class="flex justify-between gap-4">
          <dt class="text-slate-600" i18n="@@transfer.amount">Amount</dt>
          <dd class="font-money text-base font-bold text-slate-900">
            {{ amount() | thbCurrency }}
          </dd>
        </div>
        <div class="flex justify-between gap-4">
          <dt class="text-slate-600" i18n="@@transfer.fee">Fee</dt>
          <dd class="font-money text-slate-900">0.00 THB</dd>
        </div>
        @if (note().trim()) {
          <div class="flex justify-between gap-4">
            <dt class="text-slate-600" i18n="@@transfer.note">Note</dt>
            <dd class="text-slate-900 text-right">{{ note().trim() }}</dd>
          </div>
        }
      </dl>

      @if (!alreadySaved()) {
        <div class="space-y-2">
          <label class="flex items-center gap-2 text-sm text-slate-700 cursor-pointer">
            <input
              type="checkbox"
              [checked]="saveRecipient()"
              (change)="saveRecipient.set($any($event.target).checked)"
            />
            <ng-container i18n="@@transfer.save-this-recipient">Save this recipient</ng-container>
          </label>
          @if (saveRecipient()) {
            <label for="tx-nickname" class="sr-only" i18n="@@transfer.nickname">Nickname</label>
            <input
              id="tx-nickname"
              type="text"
              maxlength="60"
              placeholder="Nickname, e.g. Mom"
              i18n-placeholder="@@transfer.nickname-e-g-mom"
              [value]="nickname()"
              (input)="nickname.set($any($event.target).value)"
              class="w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
            />
          }
        </div>
      }

      <button
        type="button"
        (click)="confirmRequested.emit()"
        [disabled]="sendingOtp() || submitting()"
        class="w-full btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer disabled:opacity-50"
      >
        @if (sendingOtp()) {
          <ng-container i18n="@@transfer.sending-otp">Sending OTP…</ng-container>
        } @else {
          <ng-container i18n="@@transfer.confirm">Confirm</ng-container>
        }
      </button>
    </section>
  `,
})
export class TransferConfirmComponent {
  readonly preview = input.required<RecipientPreviewEntity>();
  readonly banks = input<readonly BankEntity[]>([]);
  readonly senderProfile = input<UserProfileEntity | null>(null);
  /** Wallet owner name, used when the profile has not loaded. */
  readonly walletFullName = input<string | null | undefined>(null);
  readonly amount = input<number | null>(null);
  readonly note = input('');
  readonly errorMessage = input<string | null>(null);
  /** The recipient is already in the saved list, so the "save" option is hidden. */
  readonly alreadySaved = input(false);
  readonly sendingOtp = input(false);
  readonly submitting = input(false);

  readonly saveRecipient = model(false);
  readonly nickname = model('');

  readonly back = output<void>();
  readonly confirmRequested = output<void>();

  protected readonly icon = recipientIcon;
  protected readonly initials = initials;

  protected bankName(code: string | null): string {
    return code ? (this.banks().find((b) => b.code === code)?.shortName ?? code) : 'PromptPay';
  }
}
