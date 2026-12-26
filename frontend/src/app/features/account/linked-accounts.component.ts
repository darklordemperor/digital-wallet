import { problemOf } from '../../core/errors/http-error';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { BankEntity, PaymentAliasEntity } from '../../domain/entities/recipient/recipient.entity';
import { LinkedAccountsFacade } from './data-access/linked-accounts.facade';
import { recipientIcon } from '../../shared/recipient/recipient-icon';
import {
  EMPTY_RECIPIENT,
  RecipientDraft,
  toRecipientInput,
  validateRecipient,
} from '../../shared/recipient/recipient-draft';
import { RecipientFieldsComponent } from '../../shared/recipient/recipient-fields.component';
import { SkeletonComponent } from '../../shared/ui/skeleton.component';

/** Phone numbers and bank accounts others can use to pay this wallet (mock PromptPay registration). */
@Component({
  selector: 'app-linked-accounts',
  imports: [RecipientFieldsComponent, SkeletonComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-5 sm:p-6 space-y-4">
      <div>
        <h2 class="text-lg font-semibold text-slate-900" i18n="@@linked-accounts.receive-money">
          Receive money
        </h2>
        <p class="text-sm text-slate-600" i18n="@@linked-accounts.link-a-phone-number-or-bank">
          Link a phone number or bank account so others can pay you with it. Demo only: ownership is
          not verified.
        </p>
      </div>

      @if (loading()) {
        <app-skeleton variant="list" [rows]="2" />
      } @else if (aliases().length > 0) {
        <ul class="divide-y divide-slate-100 rounded-xl border border-slate-200">
          @for (a of aliases(); track a.id) {
            <li class="flex items-center justify-between gap-3 px-3 py-2.5">
              <span class="flex items-center gap-2 text-sm">
                <img
                  [src]="icon(a.type, a.bankCode)"
                  alt=""
                  width="28"
                  height="28"
                  loading="lazy"
                  decoding="async"
                  class="h-7 w-7"
                />
                <span class="font-money text-slate-900">{{ a.display }}</span>
              </span>
              <button
                type="button"
                (click)="unlink(a)"
                [attr.aria-label]="'Unlink ' + a.display"
                class="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
                i18n="@@linked-accounts.unlink"
              >
                Unlink
              </button>
            </li>
          }
        </ul>
      } @else {
        <p class="text-sm text-slate-500" i18n="@@linked-accounts.nothing-linked-yet">
          Nothing linked yet.
        </p>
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
          @if (saving()) {
            <ng-container i18n="@@linked-accounts.linking">Linking…</ng-container>
          } @else {
            <ng-container i18n="@@linked-accounts.link">Link</ng-container>
          }
        </button>
      </form>
    </section>
  `,
})
export class LinkedAccountsComponent implements OnInit {
  private readonly data = inject(LinkedAccountsFacade);

  protected readonly banks = signal<readonly BankEntity[]>([]);
  protected readonly aliases = signal<readonly PaymentAliasEntity[]>([]);
  protected readonly loading = signal(true);
  protected readonly draft = signal<RecipientDraft>(EMPTY_RECIPIENT);
  protected readonly saving = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly icon = recipientIcon;

  ngOnInit(): void {
    this.data.banks().subscribe({ next: (banks) => this.banks.set(banks) });
    this.data.listAliases().subscribe({
      next: (list) => {
        this.aliases.set(list);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  protected link(): void {
    const error = validateRecipient(this.draft(), this.banks());
    if (error) {
      this.errorMessage.set(error);
      return;
    }
    this.saving.set(true);
    this.errorMessage.set(null);
    this.data.linkAlias(toRecipientInput(this.draft())).subscribe({
      next: (alias) => {
        this.aliases.update((list) => [...list, alias]);
        this.draft.set(EMPTY_RECIPIENT);
        this.saving.set(false);
      },
      error: (err: unknown) => {
        const body = problemOf(err);
        this.errorMessage.set(body?.detail ?? 'Could not link it.');
        this.saving.set(false);
      },
    });
  }

  protected unlink(alias: PaymentAliasEntity): void {
    this.data.unlinkAlias(alias.id).subscribe({
      next: () => this.aliases.update((list) => list.filter((a) => a.id !== alias.id)),
      error: () => this.errorMessage.set('Could not unlink it.'),
    });
  }
}
