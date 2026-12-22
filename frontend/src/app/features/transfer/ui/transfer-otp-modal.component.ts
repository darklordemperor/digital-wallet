import { ChangeDetectionStrategy, Component, input, model, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MockEmailEntity } from '../../../domain/entities/mailbox/mock-email.entity';
import { TransferOtpEntity } from '../../../domain/entities/transfer/transfer.entity';
import { extractOtpCode } from '../../../shared/mock-email/otp-code';

/** OTP verification dialog: code entry, mock email helpers and the final Confirm & Send. */
@Component({
  selector: 'app-transfer-otp-modal',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="fixed inset-0 z-50 bg-slate-900/50 backdrop-blur-xs flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="otp-modal-title"
    >
      <div
        class="w-full max-w-md bg-white rounded-2xl border border-slate-200 shadow-2xl p-6 space-y-4"
        data-testid="otp-box"
      >
        <div class="flex items-start justify-between gap-3">
          <div>
            <h3
              id="otp-modal-title"
              class="text-lg font-bold text-slate-900"
              i18n="@@transfer.verify-transfer"
            >
              Verify Transfer
            </h3>
            @if (otpInfo()?.method === 'EMAIL') {
              <p class="text-xs text-slate-600 mt-0.5">
                <ng-container i18n="@@transfer.we-sent-a-6-digit-code"
                  >We sent a 6-digit code to</ng-container
                >
                <span class="font-semibold text-slate-900">{{ otpInfo()!.maskedEmail }}</span>
                (ref <span class="font-mono font-semibold">{{ otpInfo()!.reference }}</span>).
              </p>
            } @else {
              <p
                class="text-xs text-slate-600 mt-0.5"
                i18n="@@transfer.enter-the-6-digit-code-from"
              >
                Enter the 6-digit code from your authenticator app.
              </p>
            }
          </div>
          <button
            type="button"
            (click)="closed.emit()"
            [disabled]="submitting()"
            aria-label="Close verification modal"
            i18n-aria-label="@@transfer.close-verification-modal"
            class="h-8 w-8 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 flex items-center justify-center cursor-pointer"
          >
            ✕
          </button>
        </div>

        @if (errorMessage(); as error) {
          <div
            role="alert"
            class="rounded-xl bg-red-50 border border-red-200 px-3.5 py-2.5 text-xs text-red-700"
          >
            {{ error }}
          </div>
        }

        <div>
          <label for="tx-otp" class="block text-sm font-medium text-slate-700 mb-1.5">
            @if (otpInfo()?.method === 'EMAIL') {
              <ng-container i18n="@@transfer.otp-email-label"
                >One-time code from your email</ng-container
              >
            } @else {
              <ng-container i18n="@@transfer.otp-app-label"
                >Code from your authenticator app</ng-container
              >
            }
          </label>
          <input
            id="tx-otp"
            inputmode="numeric"
            autocomplete="one-time-code"
            maxlength="16"
            placeholder="000000"
            [value]="otp()"
            (input)="otp.set($any($event.target).value)"
            class="font-money w-full rounded-xl border border-slate-300 px-4 py-2.5 text-center text-lg tracking-[0.35em] bg-white focus:outline-none focus:ring-2 focus:ring-blue-500"
          />
        </div>

        @if (otpInfo()?.method === 'EMAIL') {
          <div class="flex flex-wrap items-center justify-between gap-2 text-xs">
            <div class="flex items-center gap-2">
              <button
                type="button"
                (click)="mailToggled.emit()"
                class="px-3 py-1.5 rounded-lg bg-amber-50 border border-amber-200 font-medium text-amber-900 hover:bg-amber-100/70 transition-colors cursor-pointer"
              >
                @if (mail()) {
                  <ng-container i18n="@@transfer.hide-mock-email">Hide mock email</ng-container>
                } @else {
                  <ng-container i18n="@@transfer.view-mock-email">View mock email</ng-container>
                }
              </button>
              <button
                type="button"
                (click)="resendRequested.emit()"
                [disabled]="sendingOtp()"
                class="font-medium text-blue-700 hover:underline cursor-pointer disabled:opacity-50"
              >
                @if (sendingOtp()) {
                  <ng-container i18n="@@transfer.sending">Sending…</ng-container>
                } @else {
                  <ng-container i18n="@@transfer.resend-code">Resend code</ng-container>
                }
              </button>
            </div>
            <a
              routerLink="/mailbox"
              class="font-medium text-slate-500 hover:text-blue-700"
              i18n="@@transfer.open-mailbox"
            >
              Open mailbox
            </a>
          </div>

          @if (mail(); as m) {
            <div
              class="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs text-slate-700 space-y-1.5"
              data-testid="mock-email"
            >
              <div class="flex items-start justify-between gap-2">
                <div>
                  <p class="font-semibold text-slate-900">{{ m.subject }}</p>
                  <p class="text-slate-500">To: {{ m.to }} (simulated)</p>
                </div>
                @if (extractOtpCode(m.body); as extractedCode) {
                  <button
                    type="button"
                    (click)="codeUsed.emit(extractedCode)"
                    class="shrink-0 px-2.5 py-1 rounded-md bg-sky-50 border border-sky-200 font-semibold text-blue-700 hover:bg-sky-100 cursor-pointer"
                  >
                    Use {{ extractedCode }}
                  </button>
                }
              </div>
              <p class="whitespace-pre-line">{{ m.body }}</p>
            </div>
          }
        }

        <button
          type="button"
          (click)="confirmRequested.emit()"
          [disabled]="submitting() || (needsCode() && !otp().trim())"
          class="w-full btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer disabled:opacity-50"
        >
          @if (submitting()) {
            <ng-container i18n="@@transfer.sending-dots">Sending...</ng-container>
          } @else if (outcomeUnknown()) {
            <ng-container i18n="@@transfer.check-status">Check transfer status</ng-container>
          } @else {
            <ng-container i18n="@@transfer.confirm-send">Confirm &amp; Send</ng-container>
          }
        </button>
      </div>
    </div>
  `,
})
export class TransferOtpModalComponent {
  readonly otpInfo = input<TransferOtpEntity | null>(null);
  readonly errorMessage = input<string | null>(null);
  readonly submitting = input(false);
  readonly sendingOtp = input(false);
  /** The mock email shown inline when the user asks to view it. */
  readonly mail = input<MockEmailEntity | null>(null);
  readonly needsCode = input(true);
  /** The last attempt may or may not have moved money: the button re-sends the same request. */
  readonly outcomeUnknown = input(false);

  readonly otp = model('');

  readonly closed = output<void>();
  readonly mailToggled = output<void>();
  readonly resendRequested = output<void>();
  readonly codeUsed = output<string>();
  readonly confirmRequested = output<void>();

  protected readonly extractOtpCode = extractOtpCode;
}
