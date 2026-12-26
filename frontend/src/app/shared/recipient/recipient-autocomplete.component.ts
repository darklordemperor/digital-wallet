import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { startWith } from 'rxjs';
import { BankEntity, SavedRecipientEntity } from '../../domain/entities/recipient/recipient.entity';
import { SavedRecipientsFacade } from './data-access/saved-recipients.facade';
import { recipientIcon } from './recipient-icon';
import { createRecipientSearch } from './recipient-search';

let nextId = 0;

/**
 * Accessible combobox over the user's own saved recipients. Choosing one only fills the transfer form;
 * the normal "check recipient" step still runs before money moves.
 */
@Component({
  selector: 'app-recipient-autocomplete',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="space-y-2">
      <label
        [for]="inputId"
        class="block text-sm font-medium text-slate-700"
        i18n="@@recipient-autocomplete.search-saved-recipients"
        >Search saved recipients</label
      >
      <div class="flex gap-2">
        <input
          [id]="inputId"
          type="text"
          role="combobox"
          autocomplete="off"
          aria-autocomplete="list"
          [attr.aria-expanded]="open()"
          [attr.aria-controls]="listId"
          [attr.aria-activedescendant]="activeId()"
          [formControl]="query"
          (keydown)="onKeydown($event)"
          placeholder="Nickname or part of the number"
          i18n-placeholder="@@recipient-autocomplete.nickname-or-part-of-the-number"
          class="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-sm"
        />
        <label [for]="inputId + '-bank'" class="sr-only" i18n="@@recipient-autocomplete.bank-filter"
          >Bank filter</label
        >
        <select
          [id]="inputId + '-bank'"
          [formControl]="bank"
          class="rounded-xl border border-slate-300 px-2 py-2 text-sm"
        >
          <option value="" i18n="@@recipient-autocomplete.all-banks">All banks</option>
          @for (b of banks(); track b.code) {
            <option [value]="b.code">{{ b.shortName }}</option>
          }
        </select>
      </div>
      @switch (state().status) {
        @case ('loading') {
          <p class="text-xs text-slate-500" role="status" i18n="@@recipient-autocomplete.searching">
            Searching…
          </p>
        }
        @case ('empty') {
          <p
            class="text-xs text-slate-500"
            role="status"
            i18n="@@recipient-autocomplete.no-saved-recipient-matches"
          >
            No saved recipient matches.
          </p>
        }
        @case ('error') {
          <p
            class="text-xs text-red-700"
            role="alert"
            i18n="@@recipient-autocomplete.search-failed-keep-typing-to-try"
          >
            Search failed. Keep typing to try again.
          </p>
        }
      }
      <ul
        [id]="listId"
        role="listbox"
        [hidden]="!open()"
        aria-label="Saved recipients"
        i18n-aria-label="@@recipient-autocomplete.saved-recipients"
        class="rounded-xl border border-slate-200 bg-white shadow-sm divide-y divide-slate-100"
      >
        @for (item of items(); track item.id; let i = $index) {
          <li
            [id]="optionId(i)"
            role="option"
            [attr.aria-selected]="i === active()"
            (mousedown)="$event.preventDefault(); choose(item)"
            [class.bg-sky-50]="i === active()"
            class="flex items-center gap-2 px-3 py-2 text-sm cursor-pointer"
          >
            <img
              [src]="icon(item)"
              alt=""
              width="24"
              height="24"
              loading="lazy"
              decoding="async"
              class="h-6 w-6"
            />
            <span class="font-medium text-slate-900">{{ item.nickname }}</span>
            <span class="text-xs text-slate-500 font-money">{{ item.display }}</span>
          </li>
        }
      </ul>
    </div>
  `,
})
export class RecipientAutocompleteComponent {
  readonly banks = input<readonly BankEntity[]>([]);
  readonly selected = output<SavedRecipientEntity>();

  private readonly data = inject(SavedRecipientsFacade);
  protected readonly inputId = `recipient-search-${nextId++}`;
  protected readonly listId = `${this.inputId}-list`;
  protected readonly query = new FormControl('', { nonNullable: true });
  protected readonly bank = new FormControl('', { nonNullable: true });

  protected readonly state = toSignal(
    createRecipientSearch(
      this.query.valueChanges,
      this.bank.valueChanges.pipe(startWith('')),
      (q, b) => this.data.searchSaved(q, b),
    ),
    { initialValue: { status: 'idle' } as const },
  );
  protected readonly items = computed(() => {
    const s = this.state();
    return s.status === 'results' ? s.items : [];
  });
  protected readonly active = signal(-1);
  private readonly dismissed = signal(false);
  protected readonly open = computed(() => this.items().length > 0 && !this.dismissed());
  protected readonly activeId = computed(() =>
    this.open() && this.active() >= 0 ? this.optionId(this.active()) : null,
  );

  constructor() {
    // New results: reset the highlight and show the list again.
    this.query.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      this.active.set(-1);
      this.dismissed.set(false);
    });
  }

  protected optionId(index: number): string {
    return `${this.listId}-${index}`;
  }

  protected icon(item: SavedRecipientEntity): string {
    return recipientIcon(item.type, item.bankCode);
  }

  protected onKeydown(event: KeyboardEvent): void {
    const count = this.items().length;
    switch (event.key) {
      case 'ArrowDown':
        if (count) {
          event.preventDefault();
          this.dismissed.set(false);
          this.active.set((this.active() + 1) % count);
        }
        break;
      case 'ArrowUp':
        if (count) {
          event.preventDefault();
          this.active.set(this.active() <= 0 ? count - 1 : this.active() - 1);
        }
        break;
      case 'Enter':
        if (this.open() && this.active() >= 0) {
          event.preventDefault();
          this.choose(this.items()[this.active()]);
        }
        break;
      case 'Escape':
        this.dismissed.set(true);
        this.active.set(-1);
        break;
    }
  }

  protected choose(item: SavedRecipientEntity): void {
    this.selected.emit(item);
    this.dismissed.set(true);
    this.active.set(-1);
  }
}
