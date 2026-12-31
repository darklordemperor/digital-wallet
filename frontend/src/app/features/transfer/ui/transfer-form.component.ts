import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import {
  BankEntity,
  SavedRecipientEntity,
} from '../../../domain/entities/recipient/recipient.entity';
import { RecipientAutocompleteComponent } from '../../../shared/recipient/recipient-autocomplete.component';
import { RecipientDraft, formatRecipientValue } from '../../../shared/recipient/recipient-draft';
import { RecipientFieldsComponent } from '../../../shared/recipient/recipient-fields.component';
import { recipientIcon } from '../../../shared/recipient/recipient-icon';
import { maxRecipientLength } from '../domain/transfer-rules';

export type TransferForm = FormGroup<{
  amount: FormControl<number | null>;
  note: FormControl<string>;
}>;

/** Step 1 of a transfer: who gets the money, how much, and a note. */
@Component({
  selector: 'app-transfer-form',
  imports: [ReactiveFormsModule, RecipientAutocompleteComponent, RecipientFieldsComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 sm:p-8 space-y-5">
      @if (saved().length > 0) {
        <app-recipient-autocomplete [banks]="banks()" (selected)="useSaved($event)" />
      }
      @if (savedBankRecipients().length > 0) {
        <div>
          <p class="text-sm font-medium text-slate-700 mb-2" i18n="@@transfer.saved-recipients">
            Saved recipients
          </p>
          <ul class="flex flex-wrap gap-2">
            @for (s of savedBankRecipients(); track s.id) {
              <li>
                <button
                  type="button"
                  (click)="useSaved(s)"
                  class="flex items-center gap-2 rounded-full border border-slate-300 bg-white pl-1 pr-3 py-1 text-sm hover:bg-slate-50 cursor-pointer"
                >
                  <img
                    [src]="icon(s.type, s.bankCode)"
                    alt=""
                    width="24"
                    height="24"
                    loading="lazy"
                    decoding="async"
                    class="h-6 w-6"
                  />
                  <span class="font-medium text-slate-900">{{ s.nickname }}</span>
                  <span class="text-xs text-slate-500 font-money">{{ s.display }}</span>
                </button>
              </li>
            }
          </ul>
        </div>
      }

      @if (errorMessage(); as error) {
        <div
          role="alert"
          class="rounded-xl bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-700"
        >
          {{ error }}
        </div>
      }

      <form [formGroup]="form()" (ngSubmit)="submitted.emit()" class="space-y-4" novalidate>
        <app-recipient-fields
          [banks]="banks()"
          [draft]="recipient()"
          (draftChange)="recipientChange.emit($event)"
          idPrefix="tx-recipient"
        />

        <div>
          <label
            for="tx-amount"
            class="block text-sm font-medium text-slate-700 mb-1.5"
            i18n="@@transfer.amount-thb"
          >
            Amount (THB)
          </label>
          <input
            id="tx-amount"
            type="number"
            step="0.01"
            min="0.01"
            placeholder="0.00"
            formControlName="amount"
            class="font-money w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500"
          />
          @if (form().controls.amount.touched && form().controls.amount.invalid) {
            <p class="mt-1 text-xs text-red-600" i18n="@@transfer.enter-an-amount-greater-than-0">
              Enter an amount greater than 0.00.
            </p>
          }
        </div>

        <div>
          <label
            for="tx-note"
            class="block text-sm font-medium text-slate-700 mb-1.5"
            i18n="@@transfer.note-optional"
          >
            Note (optional)
          </label>
          <input
            id="tx-note"
            type="text"
            maxlength="255"
            formControlName="note"
            placeholder="Lunch split, rent, etc."
            i18n-placeholder="@@transfer.lunch-split-rent-etc"
            class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500"
          />
        </div>

        <button
          type="submit"
          [disabled]="lookingUp()"
          class="w-full btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer"
        >
          @if (lookingUp()) {
            <ng-container i18n="@@transfer.checking">Checking recipient…</ng-container>
          } @else {
            <ng-container i18n="@@transfer.review">Review Transfer</ng-container>
          }
        </button>
      </form>
    </section>
  `,
})
export class TransferFormComponent {
  readonly form = input.required<TransferForm>();
  readonly banks = input.required<readonly BankEntity[]>();
  readonly saved = input.required<readonly SavedRecipientEntity[]>();
  readonly recipient = input.required<RecipientDraft>();
  readonly errorMessage = input<string | null>(null);
  readonly lookingUp = input(false);

  readonly recipientChange = output<RecipientDraft>();
  readonly submitted = output<void>();

  // PromptPay chips hidden while PromptPay QR flow is commented out.
  protected readonly savedBankRecipients = computed(() =>
    this.saved().filter((s) => s.type === 'BANK_ACCOUNT'),
  );
  protected readonly icon = recipientIcon;

  protected useSaved(s: SavedRecipientEntity): void {
    const limit = maxRecipientLength(this.banks(), s.type, s.bankCode);
    const formatted = formatRecipientValue(s.type, s.bankCode, s.value, limit);
    this.recipientChange.emit({ type: s.type, bankCode: s.bankCode, value: formatted });
  }
}
