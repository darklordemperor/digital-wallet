import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { Bank, PaymentAlias, ProblemDetail } from '../../core/models/wallet.models';
import { RecipientApiService, recipientIcon } from '../../core/services/recipient-api.service';
import {
  EMPTY_RECIPIENT,
  RecipientDraft,
  toRecipientInput,
  validateRecipient,
} from '../../shared/recipient/recipient-draft';
import { RecipientFieldsComponent } from '../../shared/recipient/recipient-fields.component';

/** Phone numbers and bank accounts others can use to pay this wallet (mock PromptPay registration). */
@Component({
  selector: 'app-linked-accounts',
  imports: [RecipientFieldsComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-5 sm:p-6 space-y-4">
      <div>
        <h2 class="text-lg font-semibold text-slate-900">Receive money</h2>
        <p class="text-sm text-slate-600">
          Link a phone number or bank account so others can pay you with it. Demo only: ownership is
          not verified.
        </p>
      </div>

      @if (aliases().length > 0) {
        <ul class="divide-y divide-slate-100 rounded-xl border border-slate-200">
          @for (a of aliases(); track a.id) {
            <li class="flex items-center justify-between gap-3 px-3 py-2.5">
              <span class="flex items-center gap-2 text-sm">
                <img [src]="icon(a.type, a.bankCode)" alt="" class="h-7 w-7" />
                <span class="font-money text-slate-900">{{ a.display }}</span>
              </span>
              <button
                type="button"
                (click)="unlink(a)"
                [attr.aria-label]="'Unlink ' + a.display"
                class="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
              >
                Unlink
              </button>
            </li>
          }
        </ul>
      } @else {
        <p class="text-sm text-slate-500">Nothing linked yet.</p>
      }

      @if (errorMessage(); as error) {
        <p role="alert" class="text-sm text-red-700">{{ error }}</p>
      }

      <form
        (submit)="$event.preventDefault(); link()"
        class="flex flex-col gap-3 items-start"
        novalidate
      >
        <app-recipient-fields
          class="w-full"
          [banks]="banks()"
          [draft]="draft()"
          (draftChange)="draft.set($event)"
          label="Link a new one"
          idPrefix="alias"
        />
        <button
          type="submit"
          [disabled]="saving()"
          class="px-4 py-2.5 rounded-xl text-sm font-semibold text-white bg-blue-600 hover:bg-blue-700 disabled:opacity-60 cursor-pointer"
        >
          {{ saving() ? 'Linking…' : 'Link' }}
        </button>
      </form>
    </section>
  `,
})
export class LinkedAccountsComponent implements OnInit {
  private readonly api = inject(RecipientApiService);

  protected readonly banks = signal<Bank[]>([]);
  protected readonly aliases = signal<PaymentAlias[]>([]);
  protected readonly draft = signal<RecipientDraft>(EMPTY_RECIPIENT);
  protected readonly saving = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly icon = recipientIcon;

  ngOnInit(): void {
    this.api.banks().subscribe({ next: (banks) => this.banks.set(banks) });
    this.api.listAliases().subscribe({ next: (list) => this.aliases.set(list) });
  }

  protected link(): void {
    const error = validateRecipient(this.draft(), this.banks());
    if (error) {
      this.errorMessage.set(error);
      return;
    }
    this.saving.set(true);
    this.errorMessage.set(null);
    this.api.linkAlias(toRecipientInput(this.draft())).subscribe({
      next: (alias) => {
        this.aliases.update((list) => [...list, alias]);
        this.draft.set(EMPTY_RECIPIENT);
        this.saving.set(false);
      },
      error: (err: unknown) => {
        const body = err instanceof HttpErrorResponse ? (err.error as ProblemDetail | null) : null;
        this.errorMessage.set(body?.detail ?? 'Could not link it.');
        this.saving.set(false);
      },
    });
  }

  protected unlink(alias: PaymentAlias): void {
    this.api.unlinkAlias(alias.id).subscribe({
      next: () => this.aliases.update((list) => list.filter((a) => a.id !== alias.id)),
      error: () => this.errorMessage.set('Could not unlink it.'),
    });
  }
}
