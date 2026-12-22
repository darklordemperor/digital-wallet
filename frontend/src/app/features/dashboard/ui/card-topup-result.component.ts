import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { CardTopupIntentEntity } from '../../../domain/entities/card/card-topup.entity';
import { ThbCurrencyPipe } from '../../../shared/money/thb-currency.pipe';
import { cardBrandIcon } from '../domain/card-brand';

/** Step 3 of a card top-up: credited via the signed webhook, or declined / expired. */
@Component({
  selector: 'app-card-topup-result',
  imports: [ThbCurrencyPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let active = intent();
    @if (active.status === 'SUCCEEDED') {
      <div
        role="status"
        class="rounded-xl bg-emerald-50 border border-emerald-200 p-3.5 space-y-1.5 text-xs text-emerald-900"
      >
        <div class="flex items-center justify-between gap-2">
          <span class="font-semibold" i18n="@@card-topup.top-up-credited-via-signed-webhook"
            >Top-up credited via signed webhook</span
          >
          <span class="px-2 py-0.5 rounded-full bg-emerald-100 font-mono text-[11px] font-semibold">
            SUCCEEDED
          </span>
        </div>
        <p class="flex items-center gap-2">
          @if (cardBrandIcon(active.cardBrand); as brandSrc) {
            <img [src]="brandSrc" [alt]="active.cardBrand" class="h-5 w-8 rounded-xs shrink-0" />
          }
          <span>
            +{{ active.amount | thbCurrency }} from {{ active.cardBrand }} ••••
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
          (click)="startOver.emit()"
          class="mt-1 inline-block font-semibold text-emerald-800 hover:underline cursor-pointer"
          i18n="@@card-topup.top-up-again"
        >
          Top up again
        </button>
      </div>
    } @else {
      <div
        role="alert"
        class="rounded-xl bg-rose-50 border border-rose-200 p-3.5 space-y-1.5 text-xs text-rose-800"
      >
        <div class="flex items-center justify-between gap-2">
          <span class="font-semibold">Card top-up {{ active.status.toLowerCase() }}</span>
          <span class="px-2 py-0.5 rounded-full bg-rose-100 font-mono text-[11px] font-semibold">
            {{ active.status }}
          </span>
        </div>
        <p>{{ active.failureReason ?? 'The issuing bank did not authorize this charge.' }}</p>
        <button
          type="button"
          (click)="startOver.emit()"
          class="font-semibold text-rose-900 hover:underline cursor-pointer"
          i18n="@@card-topup.try-another-card"
        >
          Try another card
        </button>
      </div>
    }
  `,
})
export class CardTopupResultComponent {
  /** A settled intent: SUCCEEDED, or FAILED / EXPIRED. */
  readonly intent = input.required<CardTopupIntentEntity>();
  readonly startOver = output<void>();

  protected readonly cardBrandIcon = cardBrandIcon;
}
