import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  inject,
  input,
  model,
  signal,
} from '@angular/core';
import { BankEntity } from '../../domain/entities/recipient/recipient.entity';
import { recipientIcon } from './recipient-icon';
import {
  RecipientDraft,
  digitsOnly,
  formatPlaceholder,
  formatRecipientValue,
} from './recipient-draft';

/**
 * Recipient address input: "Bank account" or "PromptPay (phone)". For bank accounts the bank is picked
 * from a dropdown that sits inside the left edge of the number field (24px icon + caret); the field is
 * limited to the selected bank's account length.
 */
@Component({
  selector: 'app-recipient-fields',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class: 'block',
    '(document:click)': 'onDocumentClick($event)',
  },
  template: `
    <fieldset class="space-y-3">
      <legend class="block text-sm font-medium text-slate-700 mb-1.5">{{ label() }}</legend>

      <!-- PromptPay (phone) toggle paused until real PromptPay QR scan flow is implemented.
      <div class="grid grid-cols-2 gap-2" role="radiogroup" aria-label="Recipient type" i18n-aria-label="@@recipient-fields.recipient-type">
        <button
          type="button"
          role="radio"
          [attr.aria-checked]="draft().type === 'BANK_ACCOUNT'"
          (click)="setType('BANK_ACCOUNT')"
          [class]="draft().type === 'BANK_ACCOUNT' ? activeTab : idleTab" i18n="@@recipient-fields.bank-account">
          Bank account
        </button>
        <button
          type="button"
          role="radio"
          [attr.aria-checked]="draft().type === 'PROMPTPAY_PHONE'"
          (click)="setType('PROMPTPAY_PHONE')"
          [class]="draft().type === 'PROMPTPAY_PHONE' ? activeTab : idleTab" i18n="@@recipient-fields.promptpay-phone">
          PromptPay (phone)
        </button>
      </div>
      -->

      <div class="relative">
        <div
          class="flex items-stretch rounded-xl border border-slate-300 bg-white focus-within:ring-2 focus-within:ring-blue-500"
        >
          @if (draft().type === 'BANK_ACCOUNT') {
            <button
              type="button"
              [id]="idPrefix() + '-bank'"
              aria-haspopup="listbox"
              [attr.aria-expanded]="open()"
              [attr.aria-controls]="idPrefix() + '-banks'"
              [attr.aria-label]="bankTriggerLabel()"
              [title]="selectedBank()?.nameTh ?? selectBankLabel"
              (click)="toggle()"
              (keydown)="onTriggerKey($event)"
              class="flex items-center gap-1 pl-2.5 pr-2 border-r border-slate-200 rounded-l-xl hover:bg-slate-50 cursor-pointer"
            >
              <img
                [src]="icon('BANK_ACCOUNT', draft().bankCode)"
                alt=""
                width="24"
                height="24"
                class="h-6 w-6 shrink-0"
              />
              <span aria-hidden="true" class="text-[10px] text-slate-500">▾</span>
            </button>
          } @else {
            <span class="flex items-center pl-2.5 pr-2 border-r border-slate-200">
              <img
                [src]="icon('PROMPTPAY_PHONE', null)"
                alt=""
                width="24"
                height="24"
                class="h-6 w-6"
              />
            </span>
          }
          <label [for]="idPrefix() + '-value'" class="sr-only">
            @if (draft().type === 'BANK_ACCOUNT') {
              <ng-container i18n="@@recipient-fields.account-number">Account number</ng-container>
            } @else {
              <ng-container i18n="@@recipient-fields.phone-number">Phone number</ng-container>
            }
          </label>
          <input
            [id]="idPrefix() + '-value'"
            type="text"
            inputmode="numeric"
            autocomplete="off"
            [placeholder]="placeholder()"
            [value]="draft().value"
            (input)="onValueInput($event)"
            class="font-money min-w-0 flex-1 rounded-r-xl bg-transparent px-3 py-2.5 text-sm text-slate-900 focus:outline-none"
          />
          <span
            [class]="
              'flex items-center pr-3 text-xs ' +
              (isCompleteLength() ? 'text-emerald-700 font-medium' : 'text-slate-500')
            "
            [attr.data-testid]="idPrefix() + '-counter'"
            >{{ digitCount() }}/{{ targetLength() }}</span
          >
        </div>

        @if (draft().type === 'BANK_ACCOUNT' && selectedBank(); as bank) {
          <p class="mt-1 text-xs text-slate-600">{{ bank.nameTh }} &bull; {{ bank.nameEn }}</p>
        }

        @if (open()) {
          <div
            class="absolute z-30 mt-1 w-full max-w-sm rounded-xl border border-slate-200 bg-white shadow-lg"
          >
            <div class="p-2 border-b border-slate-100">
              <label
                [for]="idPrefix() + '-bank-search'"
                class="sr-only"
                i18n="@@recipient-fields.search-bank"
                >Search bank</label
              >
              <input
                [id]="idPrefix() + '-bank-search'"
                type="search"
                role="combobox"
                aria-autocomplete="list"
                [attr.aria-controls]="idPrefix() + '-banks'"
                [attr.aria-expanded]="true"
                [attr.aria-activedescendant]="
                  filtered()[active()] ? idPrefix() + '-bank-' + filtered()[active()].code : null
                "
                placeholder="Search bank"
                i18n-placeholder="@@recipient-fields.search-bank"
                autocomplete="off"
                [value]="query()"
                (input)="onQuery($any($event.target).value)"
                (keydown)="onListKey($event)"
                class="w-full rounded-lg border border-slate-300 px-2.5 py-1.5 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
            </div>
            <ul
              [id]="idPrefix() + '-banks'"
              role="listbox"
              [attr.aria-label]="'Banks'"
              class="max-h-64 overflow-y-auto py-1"
            >
              @for (bank of filtered(); track bank.code; let i = $index) {
                <li
                  role="option"
                  tabindex="-1"
                  [id]="idPrefix() + '-bank-' + bank.code"
                  (keydown.enter)="pick(bank.code)"
                  [attr.aria-selected]="draft().bankCode === bank.code"
                  [attr.aria-label]="bank.nameEn"
                  (click)="pick(bank.code)"
                  (mouseenter)="active.set(i)"
                  [class]="
                    'flex items-center gap-2.5 px-3 py-2 cursor-pointer text-sm ' +
                    (active() === i ? 'bg-sky-50' : '') +
                    (draft().bankCode === bank.code
                      ? ' font-semibold text-blue-700'
                      : ' text-slate-800')
                  "
                >
                  <img
                    [src]="icon('BANK_ACCOUNT', bank.code)"
                    alt=""
                    width="24"
                    height="24"
                    loading="lazy"
                    decoding="async"
                    class="h-6 w-6 shrink-0"
                  />
                  <span class="w-14 shrink-0">{{ bank.shortName }}</span>
                  <span class="truncate text-slate-500">{{ bank.nameTh }}</span>
                </li>
              } @empty {
                <li
                  class="px-3 py-2 text-sm text-slate-500"
                  i18n="@@recipient-fields.no-bank-matches"
                >
                  No bank matches.
                </li>
              }
            </ul>
          </div>
        }
      </div>
    </fieldset>
  `,
})
export class RecipientFieldsComponent {
  private readonly host = inject(ElementRef<HTMLElement>);

  readonly banks = input.required<readonly BankEntity[]>();
  readonly draft = model.required<RecipientDraft>();
  readonly label = input('Recipient');
  /** Prefix for element ids, so two instances can live on one page. */
  readonly idPrefix = input('recipient');

  protected readonly activeTab =
    'rounded-xl border-2 border-blue-600 bg-sky-50 py-2 text-sm font-semibold text-blue-700 cursor-pointer';
  protected readonly idleTab =
    'rounded-xl border border-slate-300 bg-white py-2 text-sm font-medium text-slate-700 cursor-pointer';

  protected readonly open = signal(false);
  protected readonly query = signal('');
  protected readonly active = signal(0);

  protected readonly selectedBank = computed(
    () => this.banks().find((b) => b.code === this.draft().bankCode) ?? null,
  );

  protected readonly filtered = computed(() => {
    const q = this.query().trim().toLowerCase();
    if (!q) {
      return this.banks();
    }
    return this.banks().filter((b) =>
      [b.shortName, b.nameEn, b.nameTh, b.code].some((field) => field.toLowerCase().includes(q)),
    );
  });

  /** Longest allowed number; GSB accepts 12 or 15 digits, so the counter shows the next valid length. */
  protected readonly targetLength = computed(() => {
    if (this.draft().type === 'PROMPTPAY_PHONE') {
      return 10;
    }
    const lengths = [...(this.selectedBank()?.accountLengths ?? [10])].sort((a, b) => a - b);
    const count = this.digitCount();
    return lengths.find((l) => l >= count) ?? lengths[lengths.length - 1];
  });

  protected readonly digitCount = computed(() => digitsOnly(this.draft().value).length);

  protected readonly maxDigits = computed(() => {
    if (this.draft().type === 'PROMPTPAY_PHONE') {
      return 10;
    }
    const lengths = this.selectedBank()?.accountLengths ?? [10];
    return Math.max(...lengths);
  });

  protected readonly isCompleteLength = computed(() => {
    const count = this.digitCount();
    if (this.draft().type === 'PROMPTPAY_PHONE') {
      return count === 10;
    }
    const lengths = this.selectedBank()?.accountLengths ?? [10];
    return lengths.includes(count);
  });

  protected readonly placeholder = computed(() =>
    formatPlaceholder(this.draft().type, this.draft().bankCode),
  );

  protected icon = recipientIcon;
  protected readonly selectBankLabel = $localize`:@@recipient-fields.select-bank:Select bank`;

  protected bankTriggerLabel(): string {
    const bank = this.selectedBank();
    return bank
      ? $localize`:@@recipient-fields.bank-change:Bank: ${bank.nameEn}:bankName: (change)`
      : this.selectBankLabel;
  }

  protected setType(type: RecipientDraft['type']): void {
    this.open.set(false);
    if (this.draft().type !== type) {
      this.draft.set({ type, bankCode: null, value: '' });
    }
  }

  protected toggle(): void {
    if (this.open()) {
      this.close();
      return;
    }
    this.query.set('');
    const current = this.banks().findIndex((b) => b.code === this.draft().bankCode);
    this.active.set(Math.max(0, current));
    this.open.set(true);
    // Focus the search box once it is rendered.
    queueMicrotask(() =>
      (this.host.nativeElement as HTMLElement)
        .querySelector<HTMLInputElement>(`#${this.idPrefix()}-bank-search`)
        ?.focus(),
    );
  }

  protected pick(bankCode: string): void {
    const bank = this.banks().find((b) => b.code === bankCode);
    const limit = Math.max(...(bank?.accountLengths ?? [10]));
    this.draft.update((d) => ({
      ...d,
      bankCode,
      value: formatRecipientValue(d.type, bankCode, d.value, limit),
    }));
    this.close();
    (this.host.nativeElement as HTMLElement)
      .querySelector<HTMLInputElement>(`#${this.idPrefix()}-value`)
      ?.focus();
  }

  protected onQuery(value: string): void {
    this.query.set(value);
    this.active.set(0);
  }

  protected onTriggerKey(event: KeyboardEvent): void {
    if (event.key === 'ArrowDown' && !this.open()) {
      event.preventDefault();
      this.toggle();
    }
  }

  protected onListKey(event: KeyboardEvent): void {
    const count = this.filtered().length;
    switch (event.key) {
      case 'ArrowDown':
        event.preventDefault();
        this.active.update((i) => Math.min(count - 1, i + 1));
        break;
      case 'ArrowUp':
        event.preventDefault();
        this.active.update((i) => Math.max(0, i - 1));
        break;
      case 'Enter': {
        event.preventDefault();
        const bank = this.filtered()[this.active()];
        if (bank) {
          this.pick(bank.code);
        }
        break;
      }
      case 'Escape':
        event.preventDefault();
        this.close();
        break;
      default:
        break;
    }
  }

  protected onDocumentClick(event: MouseEvent): void {
    if (this.open() && !(this.host.nativeElement as HTMLElement).contains(event.target as Node)) {
      this.close();
    }
  }

  protected onValueInput(event: Event): void {
    const input = event.target as HTMLInputElement;
    const d = this.draft();
    const formatted = formatRecipientValue(d.type, d.bankCode, input.value, this.maxDigits());
    if (input.value !== formatted) {
      input.value = formatted;
    }
    this.draft.update((cur) => ({ ...cur, value: formatted }));
  }

  private close(): void {
    this.open.set(false);
    this.query.set('');
  }
}
