import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

/** Footer of every admin table: total count plus Prev / Next. */
@Component({
  selector: 'app-admin-pager',
  imports: [],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="px-4 py-3 border-t border-slate-200 flex items-center justify-between text-xs text-slate-600"
    >
      <span>{{ total() }} {{ label() }}</span>
      <div class="flex gap-2">
        <button
          type="button"
          (click)="pageRequested.emit(page() - 1)"
          [disabled]="page() <= 0"
          class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
          i18n="@@admin.prev"
        >
          Prev
        </button>
        <button
          type="button"
          (click)="pageRequested.emit(page() + 1)"
          [disabled]="page() + 1 >= pages()"
          class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
          i18n="@@admin.next"
        >
          Next
        </button>
      </div>
    </div>
  `,
})
export class AdminPagerComponent {
  readonly total = input.required<number>();
  /** Plural noun after the total, e.g. "wallets". */
  readonly label = input.required<string>();
  readonly page = input.required<number>();
  readonly pages = input.required<number>();
  readonly pageRequested = output<number>();
}
