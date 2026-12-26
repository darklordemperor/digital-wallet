import { DatePipe } from '@angular/common';
import {
  AfterViewInit,
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  OnDestroy,
  OnInit,
  inject,
  signal,
  viewChild,
  effect,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import flatpickr from 'flatpickr';
import type { Instance as FlatpickrInstance } from 'flatpickr/dist/types/instance';
import { TransactionType } from '../../domain/entities/wallet/transaction.entity';
import { HistoryFilesFacade } from './data-access/history-files.facade';
import { ToastService } from '../../core/errors/toast.service';
import { ThbCurrencyPipe } from '../../shared/money/thb-currency.pipe';
import { HistoryFacade } from './data-access';

import { PeriodPreset, periodStart } from './domain/period';
import { SkeletonComponent } from '../../shared/ui/skeleton.component';

@Component({
  selector: 'app-history',
  imports: [ThbCurrencyPipe, DatePipe, RouterLink, SkeletonComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="space-y-6">
      <div>
        <h1 class="text-2xl font-bold text-slate-900" i18n="@@history.transaction-history">
          Transaction History
        </h1>
        <p class="text-sm text-slate-600" i18n="@@history.filter-by-type-or-date-range">
          Filter by type or date range across your full ledger.
        </p>
      </div>

      <!-- Filter Bar -->
      <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-4 sm:p-5 space-y-4">
        <div
          class="flex flex-wrap gap-2"
          role="group"
          aria-label="Filter by type"
          i18n-aria-label="@@history.filter-by-type"
        >
          @for (opt of typeOptions; track opt.value) {
            <button
              type="button"
              (click)="selectType(opt.value)"
              [class]="
                selectedType() === opt.value
                  ? 'bg-blue-600 text-white border-blue-600'
                  : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
              "
              class="px-3.5 py-2 rounded-xl border text-xs font-semibold min-h-10 transition-colors cursor-pointer"
            >
              {{ opt.label }}
            </button>
          }
        </div>

        <div
          class="flex flex-wrap items-center gap-2"
          role="group"
          aria-label="Quick period"
          i18n-aria-label="@@history.quick-period"
        >
          <span class="text-xs font-medium text-slate-500 mr-1" i18n="@@history.period"
            >Period:</span
          >
          @for (p of periodOptions; track p.value) {
            <button
              type="button"
              (click)="selectPeriod(p.value)"
              [class]="
                activePeriod() === p.value
                  ? 'bg-sky-50 text-blue-700 border-sky-300 font-semibold'
                  : 'bg-white text-slate-600 border-slate-200 hover:bg-slate-50'
              "
              class="px-3 py-1.5 rounded-lg border text-xs transition-colors cursor-pointer"
            >
              {{ p.label }}
            </button>
          }
        </div>

        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-12 gap-3 items-end">
          <div class="lg:col-span-4 min-w-0">
            <label
              for="filter-from"
              class="block text-xs font-medium text-slate-700 mb-1"
              i18n="@@history.from-date-time"
            >
              From date &amp; time
            </label>
            <input
              #fromInput
              id="filter-from"
              type="text"
              readonly
              placeholder="Pick start date & time"
              i18n-placeholder="@@history.pick-start-date-time"
              class="w-full h-10 rounded-xl border border-slate-300 bg-white px-3 text-sm text-slate-900 placeholder:text-slate-400 cursor-pointer focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
          </div>
          <div class="lg:col-span-4 min-w-0">
            <label
              for="filter-to"
              class="block text-xs font-medium text-slate-700 mb-1"
              i18n="@@history.to-date-time"
            >
              To date &amp; time
            </label>
            <input
              #toInput
              id="filter-to"
              type="text"
              readonly
              placeholder="Pick end date & time"
              i18n-placeholder="@@history.pick-end-date-time"
              class="w-full h-10 rounded-xl border border-slate-300 bg-white px-3 text-sm text-slate-900 placeholder:text-slate-400 cursor-pointer focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
          </div>
          <div class="sm:col-span-2 lg:col-span-4 flex items-center gap-2">
            <button
              type="button"
              (click)="applyFilters()"
              class="flex-1 h-10 btn-wallet-primary rounded-xl px-4 text-sm font-semibold whitespace-nowrap cursor-pointer"
              i18n="@@history.apply"
            >
              Apply
            </button>
            <button
              type="button"
              (click)="clearFilters()"
              class="h-10 rounded-xl border border-slate-300 bg-white px-3.5 text-sm font-medium text-slate-700 hover:bg-slate-50 whitespace-nowrap cursor-pointer"
              i18n="@@history.reset"
            >
              Reset
            </button>
            <button
              type="button"
              (click)="exportCsv()"
              [disabled]="exporting()"
              aria-label="Export CSV of the filtered transactions"
              i18n-aria-label="@@history.export-csv-of-the-filtered-transactions"
              class="h-10 rounded-xl border border-slate-300 bg-white px-3.5 text-sm font-medium text-slate-700 hover:bg-slate-50 whitespace-nowrap cursor-pointer disabled:opacity-40"
            >
              @if (exporting()) {
                <ng-container i18n="@@history.exporting">Exporting…</ng-container>
              } @else {
                <ng-container i18n="@@history.export-csv">Export CSV</ng-container>
              }
            </button>
          </div>
        </div>
        <div
          class="flex flex-wrap items-center justify-between gap-3 pt-3 border-t border-slate-100"
        >
          <div class="flex items-center gap-2">
            <label
              for="statement-month"
              class="text-xs font-medium text-slate-600"
              i18n="@@history.monthly-statement-pdf"
            >
              Monthly Statement (PDF):
            </label>
            <input
              id="statement-month"
              type="month"
              [value]="statementMonth()"
              (change)="onStatementMonthChange($event)"
              class="h-9 rounded-lg border border-slate-300 bg-white px-2.5 text-xs text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
          </div>
          <button
            type="button"
            (click)="downloadStatementPdf()"
            [disabled]="downloadingPdf()"
            aria-label="Download Statement PDF for the selected month"
            i18n-aria-label="@@history.download-statement-pdf-for-the-selected"
            class="h-9 rounded-xl border border-blue-200 bg-blue-50 px-3.5 text-xs font-semibold text-blue-700 hover:bg-blue-100 whitespace-nowrap cursor-pointer disabled:opacity-40"
          >
            @if (downloadingPdf()) {
              <ng-container i18n="@@history.generating-pdf">Generating PDF…</ng-container>
            } @else {
              <ng-container i18n="@@history.download-statement-pdf"
                >Download Statement PDF</ng-container
              >
            }
          </button>
        </div>
        @if (exportError()) {
          <p class="text-sm text-rose-600" role="alert">{{ exportError() }}</p>
        }
      </section>

      <!-- Results -->
      <section class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        @if (loading()) {
          <app-skeleton variant="list" [rows]="4" [padded]="true" />
        } @else if (items().length === 0) {
          <div
            class="p-10 text-center text-sm text-slate-500"
            i18n="@@history.no-transactions-match-your-filters"
          >
            No transactions match your filters.
          </div>
        } @else {
          <!-- Desktop Table -->
          <div class="hidden md:block overflow-x-auto">
            <table class="w-full text-left border-collapse">
              <thead>
                <tr class="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-500">
                  <th class="px-6 py-3 font-semibold" i18n="@@history.date">Date</th>
                  <th class="px-6 py-3 font-semibold" i18n="@@history.type">Type</th>
                  <th class="px-6 py-3 font-semibold" i18n="@@history.counterparty-note">
                    Counterparty / Note
                  </th>
                  <th class="px-6 py-3 font-semibold text-right" i18n="@@history.amount-thb">
                    Amount (THB)
                  </th>
                  <th class="px-6 py-3 font-semibold text-right" i18n="@@history.balance-after">
                    Balance After
                  </th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100 text-sm">
                @for (tx of items(); track tx.id) {
                  <tr class="hover:bg-slate-50/70">
                    <td class="px-6 py-4 text-slate-600 whitespace-nowrap">
                      {{ tx.createdAt | date: 'medium' }}
                    </td>
                    <td class="px-6 py-4 whitespace-nowrap">
                      <span
                        [class]="
                          tx.direction === 'CREDIT'
                            ? 'bg-emerald-50 text-emerald-700'
                            : 'bg-red-50 text-red-700'
                        "
                        class="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold"
                      >
                        {{ formatType(tx.entryType) }}
                      </span>
                    </td>
                    <td class="px-6 py-4">
                      <p class="text-slate-900">
                        {{ tx.counterpartyEmail ?? walletTopUpLabel }}
                      </p>
                      @if (tx.note) {
                        <p class="text-xs text-slate-500">{{ tx.note }}</p>
                      }
                      @if (tx.entryType === 'TRANSFER_IN' || tx.entryType === 'TRANSFER_OUT') {
                        <a
                          [routerLink]="['/transfer/receipt', tx.referenceId]"
                          [state]="{ from: '/history' }"
                          class="text-xs font-medium text-blue-700 hover:underline"
                          i18n="@@history.view-receipt"
                          >View receipt</a
                        >
                      }
                    </td>
                    <td
                      [class]="tx.direction === 'CREDIT' ? 'text-emerald-700' : 'text-red-600'"
                      class="px-6 py-4 text-right font-money font-semibold whitespace-nowrap"
                    >
                      {{ tx.direction === 'CREDIT' ? '+' : '-'
                      }}{{ tx.amount | thbCurrency: 'none' }}
                    </td>
                    <td class="px-6 py-4 text-right font-money text-slate-700 whitespace-nowrap">
                      {{ tx.balanceAfter | thbCurrency: 'none' }}
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          <!-- Mobile Stacked Cards -->
          <ul class="md:hidden divide-y divide-slate-100">
            @for (tx of items(); track tx.id) {
              <li class="p-4 space-y-2">
                <div class="flex items-center justify-between gap-2">
                  <span
                    [class]="
                      tx.direction === 'CREDIT'
                        ? 'bg-emerald-50 text-emerald-700'
                        : 'bg-red-50 text-red-700'
                    "
                    class="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold"
                  >
                    {{ formatType(tx.entryType) }}
                  </span>
                  <span
                    [class]="tx.direction === 'CREDIT' ? 'text-emerald-700' : 'text-red-600'"
                    class="font-money text-base font-bold"
                  >
                    {{ tx.direction === 'CREDIT' ? '+' : '-' }}{{ tx.amount | thbCurrency: 'none' }}
                  </span>
                </div>
                <p class="text-sm font-medium text-slate-900">
                  {{ tx.counterpartyEmail ?? walletTopUpLabel }}
                </p>
                @if (tx.note) {
                  <p class="text-xs text-slate-500">{{ tx.note }}</p>
                }
                @if (tx.entryType === 'TRANSFER_IN' || tx.entryType === 'TRANSFER_OUT') {
                  <a
                    [routerLink]="['/transfer/receipt', tx.referenceId]"
                    [state]="{ from: '/history' }"
                    class="text-xs font-medium text-blue-700 hover:underline"
                    i18n="@@history.view-receipt"
                    >View receipt</a
                  >
                }
                <div class="flex items-center justify-between text-xs text-slate-500 pt-1">
                  <span>{{ tx.createdAt | date: 'short' }}</span>
                  <span class="font-money" i18n="@@history.bal"
                    >Bal: {{ tx.balanceAfter | thbCurrency: 'none' }}</span
                  >
                </div>
              </li>
            }
          </ul>
        }

        <!-- Pagination -->
        <div
          class="px-4 sm:px-6 py-4 border-t border-slate-200 flex items-center justify-between text-xs sm:text-sm text-slate-600"
        >
          <span aria-live="polite">
            <ng-container i18n="@@history.showing-count"
              >Showing
              {items().length, plural,
                =1 {1 transaction}
                other {{{ items().length }} transactions}
              }</ng-container
            >
            @if (!hasMore()) {
              <ng-container i18n="@@history.end-of-history"> (end of history)</ng-container>
            }
          </span>
          @if (hasMore()) {
            <button
              type="button"
              (click)="loadMore()"
              [disabled]="loading()"
              class="px-3 py-2 rounded-lg border border-slate-300 bg-white font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-40 cursor-pointer"
            >
              @if (loading()) {
                <ng-container i18n="@@history.loading">Loading…</ng-container>
              } @else {
                <ng-container i18n="@@history.load-more">Load more</ng-container>
              }
            </button>
          }
        </div>
      </section>
    </div>
  `,
})
export class HistoryComponent implements OnInit, AfterViewInit, OnDestroy {
  private readonly data = inject(HistoryFilesFacade);
  private readonly toasts = inject(ToastService);
  private readonly fromInput = viewChild<ElementRef<HTMLInputElement>>('fromInput');
  private readonly toInput = viewChild<ElementRef<HTMLInputElement>>('toInput');

  private fromPicker: FlatpickrInstance | null = null;
  private toPicker: FlatpickrInstance | null = null;

  protected readonly typeOptions: { label: string; value: TransactionType | '' }[] = [
    { label: $localize`:@@history.option.all:All`, value: '' },
    { label: $localize`:@@tx.type.topup:Top Up`, value: 'TOPUP' },
    { label: $localize`:@@tx.type.received:Received`, value: 'TRANSFER_IN' },
    { label: $localize`:@@tx.type.sent:Sent`, value: 'TRANSFER_OUT' },
    { label: $localize`:@@tx.type.refund:Refund`, value: 'REVERSAL_IN' },
    { label: $localize`:@@tx.type.reversed:Reversed`, value: 'REVERSAL_OUT' },
    { label: $localize`:@@tx.type.bank-out:To another bank`, value: 'BANK_OUT' },
    { label: $localize`:@@tx.type.bank-refund:Returned by the other bank`, value: 'BANK_REFUND' },
  ];

  protected readonly periodOptions: { label: string; value: Exclude<PeriodPreset, 'custom'> }[] = [
    { label: $localize`:@@history.period.all-time:All time`, value: '' },
    { label: $localize`:@@history.period.today:Today`, value: 'today' },
    { label: $localize`:@@history.period.7d:Last 7 days`, value: '7d' },
    { label: $localize`:@@history.period.30d:Last 30 days`, value: '30d' },
    { label: $localize`:@@history.period.month:This month`, value: 'month' },
  ];

  protected readonly selectedType = signal<TransactionType | ''>('');
  protected readonly activePeriod = signal<PeriodPreset>('');
  protected readonly fromDate = signal<Date | null>(null);
  protected readonly toDate = signal<Date | null>(null);
  // Rows, cursor and loading state live in the NgRx history store (Entity + Effects); filters stay here.
  private readonly history = inject(HistoryFacade);
  protected readonly items = this.history.items;
  protected readonly hasMore = this.history.hasMore;
  protected readonly loading = this.history.loading;
  protected readonly walletTopUpLabel = $localize`:@@history.wallet-top-up:Wallet Top Up`;
  private readonly reportErrors = effect(() => {
    const error = this.history.error();
    if (error && !this.history.errorReported()) {
      this.toasts.show('error', error);
    }
  });
  protected readonly exporting = signal(false);
  protected readonly downloadingPdf = signal(false);
  protected readonly statementMonth = signal(new Date().toISOString().slice(0, 7));
  protected readonly exportError = signal<string | null>(null);

  ngOnInit(): void {
    this.reload();
  }

  ngAfterViewInit(): void {
    const fromEl = this.fromInput()?.nativeElement;
    if (fromEl) {
      this.fromPicker = flatpickr(fromEl, {
        enableTime: true,
        time_24hr: true,
        monthSelectorType: 'static',
        dateFormat: 'Y-m-d H:i',
        allowInput: false,
        onChange: (dates) => {
          this.fromDate.set(dates[0] ?? null);
          this.activePeriod.set(dates[0] || this.toDate() ? 'custom' : '');
        },
      });
    }
    const toEl = this.toInput()?.nativeElement;
    if (toEl) {
      this.toPicker = flatpickr(toEl, {
        enableTime: true,
        time_24hr: true,
        monthSelectorType: 'static',
        dateFormat: 'Y-m-d H:i',
        allowInput: false,
        onChange: (dates) => {
          this.toDate.set(dates[0] ?? null);
          this.activePeriod.set(this.fromDate() || dates[0] ? 'custom' : '');
        },
      });
    }
  }

  ngOnDestroy(): void {
    this.fromPicker?.destroy();
    this.toPicker?.destroy();
  }

  protected selectType(type: TransactionType | ''): void {
    this.selectedType.set(type);
    this.reload();
  }

  protected selectPeriod(preset: Exclude<PeriodPreset, 'custom'>): void {
    this.activePeriod.set(preset);
    if (!preset) {
      this.fromDate.set(null);
      this.toDate.set(null);
      this.fromPicker?.clear(false);
      this.toPicker?.clear(false);
      this.reload();
      return;
    }
    const now = new Date();
    const start = periodStart(preset, now) ?? now;
    this.fromDate.set(start);
    this.toDate.set(now);
    this.fromPicker?.setDate(start, false);
    this.toPicker?.setDate(now, false);
    this.reload();
  }

  protected applyFilters(): void {
    this.reload();
  }

  protected clearFilters(): void {
    this.selectedType.set('');
    this.activePeriod.set('');
    this.fromDate.set(null);
    this.toDate.set(null);
    this.fromPicker?.clear(false);
    this.toPicker?.clear(false);
    this.reload();
  }

  protected exportCsv(): void {
    this.exporting.set(true);
    this.exportError.set(null);
    const { from, to } = this.dateRange();
    this.data.exportTransactionsCsv({ type: this.selectedType(), from, to }).subscribe({
      next: (blob) => {
        // Anchor download keeps the bearer-authenticated request in HttpClient instead of a plain link.
        const url = URL.createObjectURL(blob);
        const anchor = document.createElement('a');
        anchor.href = url;
        anchor.download = `transactions-${new Date().toISOString().slice(0, 10)}.csv`;
        anchor.click();
        URL.revokeObjectURL(url);
        this.exporting.set(false);
      },
      error: () => {
        this.exportError.set('Could not export transactions. Please try again.');
        this.exporting.set(false);
      },
    });
  }

  protected onStatementMonthChange(event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    if (value) {
      this.statementMonth.set(value);
    }
  }

  protected downloadStatementPdf(): void {
    const month = this.statementMonth();
    this.downloadingPdf.set(true);
    this.exportError.set(null);
    this.data.downloadStatementPdf(month).subscribe({
      next: (blob) => {
        const url = URL.createObjectURL(blob);
        const anchor = document.createElement('a');
        anchor.href = url;
        anchor.download = `statement-${month}.pdf`;
        anchor.click();
        URL.revokeObjectURL(url);
        this.downloadingPdf.set(false);
      },
      error: () => {
        this.exportError.set('Could not generate the monthly statement PDF. Please try again.');
        this.downloadingPdf.set(false);
      },
    });
  }

  protected loadMore(): void {
    if (this.hasMore()) {
      this.history.loadMore();
    }
  }

  protected formatType(type: TransactionType): string {
    switch (type) {
      case 'TOPUP':
        return $localize`:@@tx.type.topup:Top Up`;
      case 'TRANSFER_IN':
        return $localize`:@@tx.type.received:Received`;
      case 'TRANSFER_OUT':
        return $localize`:@@tx.type.sent:Sent`;
      case 'REVERSAL_IN':
        return $localize`:@@tx.type.refund:Refund`;
      case 'REVERSAL_OUT':
        return $localize`:@@tx.type.reversed:Reversed`;
      case 'BANK_OUT':
        return $localize`:@@tx.type.bank-out:To another bank`;
      case 'BANK_REFUND':
        return $localize`:@@tx.type.bank-refund:Returned by the other bank`;
    }
  }

  private dateRange(): { from?: string; to?: string } {
    return {
      from: this.fromDate()?.toISOString(),
      to: this.toDate()?.toISOString(),
    };
  }

  /** Filters changed: the store starts again from the newest row (and cancels an older search). */
  private reload(): void {
    this.history.setFilters({ type: this.selectedType(), ...this.dateRange() });
  }
}
