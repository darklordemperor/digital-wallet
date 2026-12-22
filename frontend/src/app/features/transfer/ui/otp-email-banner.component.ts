import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { MockEmailEntity } from '../../../domain/entities/mailbox/mock-email.entity';
import { extractOtpCode } from '../../../shared/mock-email/otp-code';

/** Simulated push of the OTP email, shown above the OTP modal so the user never has to close it. */
@Component({
  selector: 'app-otp-email-banner',
  imports: [],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      role="status"
      aria-live="polite"
      data-testid="otp-email-banner"
      class="fixed top-4 right-4 z-60 max-w-sm w-[calc(100%-2rem)] rounded-2xl bg-slate-900 text-white shadow-2xl border border-slate-700 p-4 space-y-2"
    >
      <div class="flex items-start justify-between gap-2">
        <div class="min-w-0">
          <p
            class="text-[11px] font-semibold uppercase tracking-wider text-sky-300"
            i18n="@@transfer.mock-email-received"
          >
            Mock Email Received
          </p>
          <p class="text-sm font-semibold truncate mt-0.5">{{ banner().subject }}</p>
        </div>
        <button
          type="button"
          (click)="dismissed.emit()"
          aria-label="Dismiss email banner"
          i18n-aria-label="@@transfer.dismiss-email-banner"
          class="text-slate-400 hover:text-white text-xs px-1 cursor-pointer"
        >
          ✕
        </button>
      </div>
      @if (extractOtpCode(banner().body); as bannerCode) {
        <div class="flex items-center justify-between gap-3 rounded-xl bg-slate-800 px-3 py-2">
          <div>
            <p class="text-[11px] text-slate-400" i18n="@@transfer.one-time-code">One-time code</p>
            <p class="font-money text-lg font-bold tracking-widest text-sky-300">
              {{ bannerCode }}
            </p>
          </div>
          <button
            type="button"
            (click)="codeUsed.emit(bannerCode)"
            class="px-3 py-1.5 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 text-xs font-bold cursor-pointer"
            i18n="@@transfer.fill-code"
          >
            Fill code
          </button>
        </div>
      }
    </div>
  `,
})
export class OtpEmailBannerComponent {
  readonly banner = input.required<MockEmailEntity>();
  readonly dismissed = output<void>();
  readonly codeUsed = output<string>();

  protected readonly extractOtpCode = extractOtpCode;
}
