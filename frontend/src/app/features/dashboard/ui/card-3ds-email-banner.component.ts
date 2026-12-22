import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { MockEmailEntity } from '../../../domain/entities/mailbox/mock-email.entity';
import { extractOtpCode } from '../../../shared/mock-email/otp-code';

/** Simulated push of the 3-D Secure email with a one-click "Fill code". */
@Component({
  selector: 'app-card-3ds-email-banner',
  imports: [],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      role="status"
      aria-live="polite"
      data-testid="card-3ds-email-banner"
      class="fixed top-4 right-4 z-60 max-w-sm w-[calc(100%-2rem)] rounded-2xl bg-slate-900 text-white shadow-2xl border border-slate-700 p-4 space-y-2"
    >
      <div class="flex items-start justify-between gap-2">
        <div class="min-w-0">
          <p
            class="text-[11px] font-semibold uppercase tracking-wider text-sky-300"
            i18n="@@card-topup.mock-3ds-email-received"
          >
            Mock 3DS Email Received
          </p>
          <p class="text-sm font-semibold truncate mt-0.5">{{ banner().subject }}</p>
        </div>
        <button
          type="button"
          (click)="dismissed.emit()"
          aria-label="Dismiss 3DS email banner"
          i18n-aria-label="@@card-topup.dismiss-3ds-email-banner"
          class="text-slate-400 hover:text-white text-xs px-1 cursor-pointer"
        >
          ✕
        </button>
      </div>
      @if (extractOtpCode(banner().body); as bannerCode) {
        <div class="flex items-center justify-between gap-3 rounded-xl bg-slate-800 px-3 py-2">
          <div>
            <p class="text-[11px] text-slate-400" i18n="@@card-topup.3ds-one-time-code">
              3DS one-time code
            </p>
            <p class="font-money text-lg font-bold tracking-widest text-sky-300">
              {{ bannerCode }}
            </p>
          </div>
          <button
            type="button"
            (click)="codeUsed.emit(bannerCode)"
            class="px-3 py-1.5 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 text-xs font-bold cursor-pointer"
            i18n="@@card-topup.fill-code"
          >
            Fill code
          </button>
        </div>
      }
    </div>
  `,
})
export class Card3dsEmailBannerComponent {
  readonly banner = input.required<MockEmailEntity>();
  readonly dismissed = output<void>();
  readonly codeUsed = output<string>();

  protected readonly extractOtpCode = extractOtpCode;
}
