import { DatePipe, DecimalPipe, formatDate } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  LOCALE_ID,
  OnInit,
  computed,
  inject,
  input,
  signal,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { Bank, ProblemDetail, TransferReceipt } from '../../core/models/wallet.models';
import { RecipientApiService, recipientIcon } from '../../core/services/recipient-api.service';
import { WalletApiService } from '../../core/services/wallet-api.service';
import { ReceiptImageService } from './receipt-image';

/** Receipt of one transfer: details, save as PNG, and add to favorites (sender only). */
@Component({
  selector: 'app-receipt',
  imports: [DecimalPipe, DatePipe, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="max-w-md mx-auto space-y-4">
      <div class="flex items-center">
        <a
          [routerLink]="backRoute"
          class="inline-flex items-center gap-1.5 px-2.5 py-1.5 -ml-2.5 rounded-lg text-sm font-medium text-slate-600 hover:text-slate-900 hover:bg-slate-100 transition-colors"
        >
          <svg
            viewBox="0 0 24 24"
            class="h-4 w-4"
            fill="none"
            stroke="currentColor"
            stroke-width="2.2"
            aria-hidden="true"
          >
            <path stroke-linecap="round" stroke-linejoin="round" d="M15.75 19.5 8.25 12l7.5-7.5" />
          </svg>
          <span>Back</span>
        </a>
      </div>

      @if (error(); as message) {
        <div
          role="alert"
          class="rounded-xl bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-700"
        >
          {{ message }}
        </div>
      }

      @if (receipt(); as r) {
        <article
          class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden"
          aria-labelledby="receipt-title"
          data-testid="receipt"
        >
          <header class="bg-wallet-hero text-white px-5 py-4 flex items-center justify-between">
            <span class="font-semibold">Digital Wallet</span>
            <span class="text-xs text-sky-100">Transfer receipt</span>
          </header>

          <div class="px-5 pt-6 pb-4 text-center space-y-2">
            <div
              [class]="
                'mx-auto h-12 w-12 rounded-full flex items-center justify-center text-xl font-bold ' +
                (r.status === 'REVERSED'
                  ? 'bg-amber-100 text-amber-700'
                  : 'bg-emerald-100 text-emerald-700')
              "
              aria-hidden="true"
            >
              {{ r.status === 'REVERSED' ? '↺' : '✓' }}
            </div>
            <h1 id="receipt-title" class="text-lg font-bold text-slate-900">
              {{ r.status === 'REVERSED' ? 'Transfer reversed' : 'Transfer successful' }}
            </h1>
            <p class="font-money text-3xl font-bold text-slate-900" data-testid="receipt-amount">
              {{ r.amount | number: '1.2-2' }} THB
            </p>
          </div>

          <div class="mx-5 flex items-center gap-3 rounded-xl border border-slate-200 p-3">
            <img
              [src]="icon(r.recipientType, r.recipientBankCode)"
              alt=""
              width="24"
              height="24"
              class="h-6 w-6"
            />
            <div class="min-w-0">
              <p class="font-semibold text-slate-900 truncate">{{ r.recipientName }}</p>
              <p class="text-xs text-slate-600 font-money truncate">{{ r.recipientDisplay }}</p>
            </div>
          </div>

          <dl class="px-5 py-4 space-y-2.5 text-sm">
            <div class="flex justify-between gap-4">
              <dt class="text-slate-500">From</dt>
              <dd class="font-medium text-slate-900">{{ r.senderName }}</dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-500">Date</dt>
              <dd class="font-medium text-slate-900">
                {{ r.createdAt | date: 'd MMM y, HH:mm:ss' }}
              </dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-500">Reference</dt>
              <dd class="font-mono text-slate-900" data-testid="receipt-ref">{{ r.reference }}</dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-500">Fee</dt>
              <dd class="font-money text-slate-900">{{ r.fee | number: '1.2-2' }} THB</dd>
            </div>
            @if (r.note) {
              <div class="flex justify-between gap-4">
                <dt class="text-slate-500">Note</dt>
                <dd class="text-slate-900 text-right">{{ r.note }}</dd>
              </div>
            }
            @if (r.balanceAfter !== null) {
              <div class="flex justify-between gap-4 border-t border-slate-100 pt-2.5">
                <dt class="text-slate-500">Balance after</dt>
                <dd class="font-money font-semibold text-slate-900">
                  {{ r.balanceAfter | number: '1.2-2' }} THB
                </dd>
              </div>
            }
          </dl>
        </article>

        <div class="grid grid-cols-2 gap-3">
          <button
            type="button"
            (click)="saveImage()"
            [disabled]="saving()"
            class="rounded-xl border border-slate-300 bg-white py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer disabled:opacity-50"
          >
            {{ saving() ? 'Saving…' : 'Save as image' }}
          </button>
          @if (r.viewerRole === 'SENDER') {
            @if (favoriteSaved()) {
              <span
                class="rounded-xl border border-amber-200 bg-amber-50 py-2.5 text-center text-sm font-semibold text-amber-700"
                role="status"
                >★ In favorites</span
              >
            } @else {
              <button
                type="button"
                (click)="showFavoriteForm.set(!showFavoriteForm())"
                class="rounded-xl border border-amber-300 bg-white py-2.5 text-sm font-semibold text-amber-700 hover:bg-amber-50 cursor-pointer"
              >
                ☆ Add to favorites
              </button>
            }
          }
        </div>

        @if (showFavoriteForm() && !favoriteSaved()) {
          <form
            (submit)="$event.preventDefault(); addFavorite()"
            class="flex gap-2"
            aria-label="Add to favorites"
          >
            <label for="favorite-nickname" class="sr-only">Nickname</label>
            <input
              id="favorite-nickname"
              maxlength="60"
              [placeholder]="'Nickname, e.g. ' + r.recipientName"
              [value]="nickname()"
              (input)="nickname.set($any($event.target).value)"
              class="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <button
              type="submit"
              [disabled]="saving()"
              class="rounded-xl bg-amber-500 px-4 py-2 text-sm font-semibold text-white hover:bg-amber-600 cursor-pointer"
            >
              Save
            </button>
          </form>
        }
      } @else if (!error()) {
        <p class="text-sm text-slate-500">Loading receipt…</p>
      }
    </div>
  `,
})
export class ReceiptComponent implements OnInit {
  private readonly api = inject(WalletApiService);
  private readonly recipients = inject(RecipientApiService);
  private readonly locale = inject(LOCALE_ID);
  private readonly images = inject(ReceiptImageService);

  /** Route parameter (component input binding). */
  readonly id = input.required<string>();

  protected readonly backRoute = resolveBackRoute();
  protected readonly receipt = signal<TransferReceipt | null>(null);
  protected readonly banks = signal<Bank[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly favoriteSaved = signal(false);
  protected readonly showFavoriteForm = signal(false);
  protected readonly nickname = signal('');
  protected readonly icon = recipientIcon;

  protected readonly channelLabel = computed(() => {
    const r = this.receipt();
    if (!r) {
      return '';
    }
    if (r.recipientType === 'BANK_ACCOUNT') {
      return this.banks().find((b) => b.code === r.recipientBankCode)?.shortName ?? 'Bank';
    }
    return r.recipientType === 'PROMPTPAY_PHONE' ? 'PromptPay' : 'Email';
  });

  ngOnInit(): void {
    this.recipients.banks().subscribe({ next: (banks) => this.banks.set(banks) });
    this.api.getReceipt(this.id()).subscribe({
      next: (r) => this.receipt.set(r),
      error: (err: unknown) => this.error.set(problem(err) ?? 'This receipt is not available.'),
    });
  }

  protected saveImage(): void {
    const r = this.receipt();
    if (!r) {
      return;
    }
    this.saving.set(true);
    const finish = (img: HTMLImageElement | null) => {
      const canvas = this.images.draw({
        receipt: r,
        channelLabel: this.channelLabel(),
        dateText: formatDate(r.createdAt, 'd MMM y, HH:mm:ss', this.locale),
        icon: img,
      });
      this.images
        .download(canvas, `receipt-${r.reference}.png`)
        .catch(() => this.error.set('Could not save the image.'))
        .finally(() => this.saving.set(false));
    };
    void this.images.loadIcon(recipientIcon(r.recipientType, r.recipientBankCode)).then(finish);
  }

  protected addFavorite(): void {
    const r = this.receipt();
    if (!r) {
      return;
    }
    this.saving.set(true);
    this.api.addFavorite(r.transferId, this.nickname()).subscribe({
      next: () => {
        this.saving.set(false);
        this.favoriteSaved.set(true);
      },
      error: (err: unknown) => {
        this.saving.set(false);
        this.error.set(problem(err) ?? 'Could not add to favorites.');
      },
    });
  }
}

function resolveBackRoute(): string {
  const from = (typeof history !== 'undefined' ? history.state?.from : null) as unknown;
  return from === '/history' ? '/history' : '/transfer';
}

function problem(err: unknown): string | null {
  return err instanceof HttpErrorResponse
    ? ((err.error as ProblemDetail | null)?.detail ?? null)
    : null;
}
