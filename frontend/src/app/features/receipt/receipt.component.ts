import { problemOf } from '../../core/errors/http-error';
import { DatePipe, formatDate } from '@angular/common';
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
import { BankEntity } from '../../domain/entities/recipient/recipient.entity';
import { TransferReceiptEntity } from '../../domain/entities/transfer/transfer.entity';
import { recipientIcon } from '../../shared/recipient/recipient-icon';
import { ReceiptFacade } from './data-access/receipt.facade';
import { ReceiptImageService } from './receipt-image';
import { ThbCurrencyPipe } from '../../shared/money/thb-currency.pipe';
import { BrowserCapabilityDirective } from '../../shared/directives/browser-capability.directive';
import { ExportOutcome, ReceiptExportService } from './receipt-export.service';
import { BrowserCapabilityService } from '../../core/permissions/browser-capability.service';
import { SkeletonComponent } from '../../shared/ui/skeleton.component';

/** Receipt of one transfer: details, save as PNG, and add to favorites (sender only). */
@Component({
  selector: 'app-receipt',
  imports: [ThbCurrencyPipe, DatePipe, RouterLink, BrowserCapabilityDirective, SkeletonComponent],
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
          <span i18n="@@receipt.back">Back</span>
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
            <span class="font-semibold" i18n="@@receipt.digital-wallet">Digital Wallet</span>
            <span class="text-xs text-sky-100" i18n="@@receipt.transfer-receipt"
              >Transfer receipt</span
            >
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
              @if (r.status === 'REVERSED') {
                <ng-container i18n="@@receipt.reversed">Transfer reversed</ng-container>
              } @else {
                <ng-container i18n="@@receipt.success">Transfer successful</ng-container>
              }
            </h1>
            <p class="font-money text-3xl font-bold text-slate-900" data-testid="receipt-amount">
              {{ r.amount | thbCurrency }}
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
              <dt class="text-slate-500" i18n="@@receipt.from">From</dt>
              <dd class="font-medium text-slate-900">{{ r.senderName }}</dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-500" i18n="@@receipt.date">Date</dt>
              <dd class="font-medium text-slate-900">
                {{ r.createdAt | date: 'd MMM y, HH:mm:ss' }}
              </dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-500" i18n="@@receipt.reference">Reference</dt>
              <dd class="font-mono text-slate-900" data-testid="receipt-ref">{{ r.reference }}</dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-500" i18n="@@receipt.fee">Fee</dt>
              <dd class="font-money text-slate-900">{{ r.fee | thbCurrency }}</dd>
            </div>
            @if (r.note) {
              <div class="flex justify-between gap-4">
                <dt class="text-slate-500" i18n="@@receipt.note">Note</dt>
                <dd class="text-slate-900 text-right">{{ r.note }}</dd>
              </div>
            }
            @if (r.balanceAfter !== null) {
              <div class="flex justify-between gap-4 border-t border-slate-100 pt-2.5">
                <dt class="text-slate-500" i18n="@@receipt.balanceAfter">Balance after</dt>
                <dd class="font-money font-semibold text-slate-900">
                  {{ r.balanceAfter | thbCurrency }}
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
            @if (saving()) {
              <ng-container i18n="@@receipt.saving">Saving…</ng-container>
            } @else {
              <ng-container i18n="@@receipt.save-as-image">Save as image</ng-container>
            }
          </button>
          <button
            *appBrowserCapability="'saveFilePicker'"
            type="button"
            (click)="saveAsFile()"
            [disabled]="!png()"
            class="rounded-xl border border-slate-300 bg-white py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer disabled:opacity-50"
            i18n="@@receipt.save-as"
          >
            Save as…
          </button>
          @if (shareable()) {
            <button
              type="button"
              (click)="shareImage()"
              class="rounded-xl border border-slate-300 bg-white py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
              i18n="@@receipt.share-receipt"
            >
              Share receipt
            </button>
          }
          @if (r.viewerRole === 'SENDER') {
            @if (favoriteSaved()) {
              <span
                class="rounded-xl border border-amber-200 bg-amber-50 py-2.5 text-center text-sm font-semibold text-amber-700"
                role="status"
                i18n="@@receipt.in-favorites"
                >★ In favorites</span
              >
            } @else {
              <button
                type="button"
                (click)="showFavoriteForm.set(!showFavoriteForm())"
                class="rounded-xl border border-amber-300 bg-white py-2.5 text-sm font-semibold text-amber-700 hover:bg-amber-50 cursor-pointer"
                i18n="@@receipt.add-to-favorites"
              >
                ☆ Add to favorites
              </button>
            }
          }
        </div>

        @if (exportMessage(); as message) {
          <p class="text-sm text-slate-600" role="status">{{ message }}</p>
        }

        @if (showFavoriteForm() && !favoriteSaved()) {
          <form
            (submit)="$event.preventDefault(); addFavorite()"
            class="flex gap-2"
            aria-label="Add to favorites"
            i18n-aria-label="@@receipt.add-to-favorites-2"
          >
            <label for="favorite-nickname" class="sr-only" i18n="@@receipt.nickname"
              >Nickname</label
            >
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
              i18n="@@receipt.save"
            >
              Save
            </button>
          </form>
        }
      } @else if (!error()) {
        <app-skeleton variant="receipt" [rows]="5">
          <ng-container i18n="@@receipt.loading-receipt">Loading receipt…</ng-container>
        </app-skeleton>
      }
    </div>
  `,
})
export class ReceiptComponent implements OnInit {
  private readonly data = inject(ReceiptFacade);
  private readonly locale = inject(LOCALE_ID);
  private readonly images = inject(ReceiptImageService);
  private readonly exporter = inject(ReceiptExportService);
  private readonly capabilities = inject(BrowserCapabilityService);
  protected readonly png = signal<Blob | null>(null);
  protected readonly exportMessage = signal<string | null>(null);
  protected readonly shareable = computed(() => {
    const png = this.png();
    const r = this.receipt();
    return png !== null && r !== null && this.exporter.canShare(png, this.fileName(r));
  });

  /** Route parameter (component input binding). */
  readonly id = input.required<string>();

  protected readonly backRoute = resolveBackRoute();
  protected readonly receipt = signal<TransferReceiptEntity | null>(null);
  protected readonly banks = signal<readonly BankEntity[]>([]);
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
    this.data.banks().subscribe({ next: (banks) => this.banks.set(banks) });
    this.data.getReceipt(this.id()).subscribe({
      next: (r) => {
        this.receipt.set(r);
        this.preparePng(r);
      },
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

  /** Renders the PNG once after load, so Save As / Share run synchronously inside the click. */
  private preparePng(r: TransferReceiptEntity): void {
    // Only worth rendering ahead when there is something to use it for; the download button draws on click.
    if (
      !this.capabilities.supports('saveFilePicker') &&
      !this.capabilities.supports('shareFiles')
    ) {
      return;
    }
    void this.images
      .loadIcon(recipientIcon(r.recipientType, r.recipientBankCode))
      .then((icon) => {
        const canvas = this.images.draw({
          receipt: r,
          channelLabel: this.channelLabel(),
          dateText: formatDate(r.createdAt, 'd MMM y, HH:mm:ss', this.locale),
          icon,
        });
        return this.images.toPng(canvas).then((png) => this.png.set(png));
      })
      .catch(() => this.png.set(null));
  }

  protected saveAsFile(): void {
    const png = this.png();
    const r = this.receipt();
    if (png && r) {
      void this.exporter
        .saveAs(png, this.fileName(r))
        .then((outcome) => this.report(outcome, 'saved'));
    }
  }

  protected shareImage(): void {
    const png = this.png();
    const r = this.receipt();
    if (png && r) {
      void this.exporter
        .share(png, this.fileName(r), `Transfer receipt ${r.reference}`)
        .then((outcome) => this.report(outcome, 'shared'));
    }
  }

  private report(outcome: ExportOutcome, verb: string): void {
    const messages: Record<ExportOutcome, string | null> = {
      done: `Receipt ${verb}.`,
      cancelled: null,
      denied: 'Your browser did not allow this. Use "Save as image" instead.',
      unsupported: 'This browser cannot do that. Use "Save as image" instead.',
      failed: 'Something went wrong. Use "Save as image" instead.',
    };
    this.exportMessage.set(messages[outcome]);
  }

  private fileName(r: TransferReceiptEntity): string {
    return `receipt-${r.reference}.png`;
  }

  protected addFavorite(): void {
    const r = this.receipt();
    if (!r) {
      return;
    }
    this.saving.set(true);
    this.data.addFavorite(r.transferId, this.nickname()).subscribe({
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
  return problemOf(err)?.detail ?? null;
}
