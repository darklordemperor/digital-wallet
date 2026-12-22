import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { SavedCardEntity } from '../../../domain/entities/card/card-topup.entity';
import { cardBrandIcon } from '../domain/card-brand';

/** Saved card chips: pick one (only the CVV is asked again) or remove it. */
@Component({
  selector: 'app-saved-cards',
  imports: [],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="space-y-1.5">
      <p class="text-xs font-medium text-slate-600" i18n="@@card-topup.saved-cards">Saved cards</p>
      <div class="flex flex-wrap gap-1.5">
        @for (card of cards(); track card.id) {
          <div
            [class]="
              selectedId() === card.id
                ? 'border-blue-500 bg-sky-50 text-blue-800'
                : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
            "
            class="inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1 text-xs transition-colors"
          >
            <button
              type="button"
              (click)="cardSelected.emit(card.id)"
              class="flex items-center gap-1.5 cursor-pointer"
            >
              @if (cardBrandIcon(card.brand); as brandSrc) {
                <img [src]="brandSrc" [alt]="card.brand" class="h-4 w-6.5 rounded-xs shrink-0" />
              }
              <span class="font-mono">•••• {{ card.last4 }}</span>
              @if (card.nickname) {
                <span class="text-slate-500">({{ card.nickname }})</span>
              }
            </button>
            <button
              type="button"
              (click)="cardRemoved.emit(card.id)"
              aria-label="Remove saved card"
              i18n-aria-label="@@card-topup.remove-saved-card"
              class="text-slate-400 hover:text-rose-600 cursor-pointer ml-0.5"
            >
              ✕
            </button>
          </div>
        }
        @if (selectedId()) {
          <button
            type="button"
            (click)="cardSelected.emit(null)"
            class="rounded-lg border border-dashed border-slate-300 px-2.5 py-1 text-xs text-slate-600 hover:bg-slate-50 cursor-pointer"
            i18n="@@card-topup.new-card"
          >
            + New card
          </button>
        }
      </div>
    </div>
  `,
})
export class SavedCardsComponent {
  readonly cards = input.required<readonly SavedCardEntity[]>();
  readonly selectedId = input<string | null>(null);
  /** A saved card id, or null for "+ New card". */
  readonly cardSelected = output<string | null>();
  readonly cardRemoved = output<string>();

  protected readonly cardBrandIcon = cardBrandIcon;
}
