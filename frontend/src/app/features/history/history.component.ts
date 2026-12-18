import { DatePipe, DecimalPipe } from '@angular/common';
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
} from '@angular/core';
import { RouterLink } from '@angular/router';
import flatpickr from 'flatpickr';
import type { Instance as FlatpickrInstance } from 'flatpickr/dist/types/instance';
import { TransactionEntryType, TransactionItem } from '../../core/models/wallet.models';
import { WalletApiService } from '../../core/services/wallet-api.service';

type PeriodPreset = '' | 'today' | '7d' | '30d' | 'month' | 'custom';

@Component({
  selector: 'app-history',
  imports: [DecimalPipe, DatePipe, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="space-y-6">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">Transaction History</h1>
        <p class="text-sm text-slate-600">Filter by type or date range across your full ledger.</p>
      </div>

      <!-- Filter Bar -->
      <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-4 sm:p-5 space-y-4">
        <div class="flex flex-wrap gap-2" role="group" aria-label="Filter by type">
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

        <div class="flex flex-wrap items-center gap-2" role="group" aria-label="Quick period">
          <span class="text-xs font-medium text-slate-500 mr-1">Period:</span>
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
            <label for="filter-from" class="block text-xs font-medium text-slate-700 mb-1">
              From date &amp; time
            </label>
            <input
              #fromInput
              id="filter-from"
              type="text"
              readonly
              placeholder="Pick start date & time"
              class="w-full h-10 rounded-xl border border-slate-300 bg-white px-3 text-sm text-slate-900 placeholder:text-slate-400 cursor-pointer focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
          </div>
          <div class="lg:col-span-4 min-w-0">
            <label for="filter-to" class="block text-xs font-medium text-slate-700 mb-1">
              To date &amp; time
            </label>
            <input
              #toInput
              id="filter-to"
              type="text"
              readonly
              placeholder="Pick end date & time"
              class="w-full h-10 rounded-xl border border-slate-300 bg-white px-3 text-sm text-slate-900 placeholder:text-slate-400 cursor-pointer focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
          </div>
          <div class="sm:col-span-2 lg:col-span-4 flex items-center gap-2">
            <button
              type="button"
              (click)="applyFilters()"
              class="flex-1 h-10 btn-wallet-primary rounded-xl px-4 text-sm font-semibold whitespace-nowrap cursor-pointer"
            >
              Apply
            </button>
            <button
              type="button"
              (click)="clearFilters()"
              class="h-10 rounded-xl border border-slate-300 bg-white px-3.5 text-sm font-medium text-slate-700 hover:bg-slate-50 whitespace-nowrap cursor-pointer"
            >
              Reset
            </button>
            <button
              type="button"
              (click)="exportCsv()"
              [disabled]="exporting()"
              aria-label="Export filtered transactions as CSV"
              class="h-10 rounded-xl border border-slate-300 bg-white px-3.5 text-sm font-medium text-slate-700 hover:bg-slate-50 whitespace-nowrap cursor-pointer disabled:opacity-40"
            >
              {{ exporting() ? 'Exporting…' : 'Export CSV' }}
            </button>
          </div>
        </div>
        <div
          class="flex flex-wrap items-center justify-between gap-3 pt-3 border-t border-slate-100"
        >
          <div class="flex items-center gap-2">
            <label for="statement-month" class="text-xs font-medium text-slate-600">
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
            aria-label="Download monthly statement as PDF"
            class="h-9 rounded-xl border border-blue-200 bg-blue-50 px-3.5 text-xs font-semibold text-blue-700 hover:bg-blue-100 whitespace-nowrap cursor-pointer disabled:opacity-40"
          >
            {{ downloadingPdf() ? 'Generating PDF…' : 'Download Statement PDF' }}
          </button>
        </div>
        @if (exportError()) {
          <p class="text-sm text-rose-600" role="alert">{{ exportError() }}</p>
        }
      </section>

      <!-- Results -->
      <section class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        @if (loading()) {
          <div class="p-6 space-y-3">
            <div class="h-12 bg-slate-100 rounded-xl animate-pulse"></div>
            <div class="h-12 bg-slate-100 rounded-xl animate-pulse"></div>
            <div class="h-12 bg-slate-100 rounded-xl animate-pulse"></div>
          </div>
        } @else if (items().length === 0) {
          <div class="p-10 text-center text-sm text-slate-500">
            No transactions match your filters.
          </div>
        } @else {
          <!-- Desktop Table -->
          <div class="hidden md:block overflow-x-auto">
            <table class="w-full text-left border-collapse">
              <thead>
                <tr class="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-500">
                  <th class="px-6 py-3 font-semibold">Date</th>
                  <th class="px-6 py-3 font-semibold">Type</th>
                  <th class="px-6 py-3 font-semibold">Counterparty / Note</th>
                  <th class="px-6 py-3 font-semibold text-right">Amount (THB)</th>
                  <th class="px-6 py-3 font-semibold text-right">Balance After</th>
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
                        {{ tx.counterpartyEmail ?? 'Wallet Top Up' }}
                      </p>
                      @if (tx.note) {
                        <p class="text-xs text-slate-500">{{ tx.note }}</p>
                      }
                      @if (tx.entryType === 'TRANSFER_IN' || tx.entryType === 'TRANSFER_OUT') {
                        <a
                          [routerLink]="['/transfer/receipt', tx.referenceId]"
                          [state]="{ from: '/history' }"
                          class="text-xs font-medium text-blue-700 hover:underline"
                          >View receipt</a
                        >
                      }
                    </td>
                    <td
                      [class]="tx.direction === 'CREDIT' ? 'text-emerald-600' : 'text-red-600'"
                      class="px-6 py-4 text-right font-money font-semibold whitespace-nowrap"
                    >
                      {{ tx.direction === 'CREDIT' ? '+' : '-' }}{{ tx.amount | number: '1.2-2' }}
                    </td>
                    <td class="px-6 py-4 text-right font-money text-slate-700 whitespace-nowrap">
                      {{ tx.balanceAfter | number: '1.2-2' }}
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
                    [class]="tx.direction === 'CREDIT' ? 'text-emerald-600' : 'text-red-600'"
                    class="font-money text-base font-bold"
                  >
                    {{ tx.direction === 'CREDIT' ? '+' : '-' }}{{ tx.amount | number: '1.2-2' }}
                  </span>
                </div>
                <p class="text-sm font-medium text-slate-900">
                  {{ tx.counterpartyEmail ?? 'Wallet Top Up' }}
                </p>
                @if (tx.note) {
                  <p class="text-xs text-slate-500">{{ tx.note }}</p>
                }
                @if (tx.entryType === 'TRANSFER_IN' || tx.entryType === 'TRANSFER_OUT') {
                  <a
                    [routerLink]="['/transfer/receipt', tx.referenceId]"
                    [state]="{ from: '/history' }"
                    class="text-xs font-medium text-blue-700 hover:underline"
                    >View receipt</a
                  >
                }
                <div class="flex items-center justify-between text-xs text-slate-500 pt-1">
                  <span>{{ tx.createdAt | date: 'short' }}</span>
                  <span class="font-money">Bal: {{ tx.balanceAfter | number: '1.2-2' }}</span>
                </div>
              </li>
            }
          </ul>
        }

        <!-- Pagination -->
        <div
          class="px-4 sm:px-6 py-4 border-t border-slate-200 flex items-center justify-between text-xs sm:text-sm text-slate-600"
        >
          <span>
            Showing {{ items().length }} of {{ totalElements() }} (Page
            {{ totalPages() === 0 ? 0 : page() + 1 }} of {{ totalPages() }})
          </span>
          <div class="flex gap-2">
            <button
              type="button"
              (click)="goToPage(page() - 1)"
              [disabled]="page() <= 0 || loading()"
              class="px-3 py-2 rounded-lg border border-slate-300 bg-white font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-40 cursor-pointer"
            >
              Prev
            </button>
            <button
              type="button"
              (click)="goToPage(page() + 1)"
              [disabled]="page() + 1 >= totalPages() || loading()"
              class="px-3 py-2 rounded-lg border border-slate-300 bg-white font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-40 cursor-pointer"
            >
              Next
            </button>
          </div>
        </div>
      </section>
    </div>
  `,
})
export class HistoryComponent implements OnInit, AfterViewInit, OnDestroy {
  private readonly api = inject(WalletApiService);
  private readonly fromInput = viewChild<ElementRef<HTMLInputElement>>('fromInput');
  private readonly toInput = viewChild<ElementRef<HTMLInputElement>>('toInput');

  private fromPicker: FlatpickrInstance | null = null;
  private toPicker: FlatpickrInstance | null = null;

  protected readonly typeOptions: { label: string; value: TransactionEntryType | '' }[] = [
    { label: 'All', value: '' },
    { label: 'Top Up', value: 'TOPUP' },
    { label: 'Received', value: 'TRANSFER_IN' },
    { label: 'Sent', value: 'TRANSFER_OUT' },
    { label: 'Refund', value: 'REVERSAL_IN' },
    { label: 'Reversed', value: 'REVERSAL_OUT' },
  ];

  protected readonly periodOptions: { label: string; value: Exclude<PeriodPreset, 'custom'> }[] = [
    { label: 'All time', value: '' },
    { label: 'Today', value: 'today' },
    { label: 'Last 7 days', value: '7d' },
    { label: 'Last 30 days', value: '30d' },
    { label: 'This month', value: 'month' },
  ];

  protected readonly selectedType = signal<TransactionEntryType | ''>('');
  protected readonly activePeriod = signal<PeriodPreset>('');
  protected readonly fromDate = signal<Date | null>(null);
  protected readonly toDate = signal<Date | null>(null);
  protected readonly items = signal<TransactionItem[]>([]);
  protected readonly page = signal(0);
  protected readonly totalElements = signal(0);
  protected readonly totalPages = signal(0);
  protected readonly loading = signal(true);
  protected readonly exporting = signal(false);
  protected readonly downloadingPdf = signal(false);
  protected readonly statementMonth = signal(new Date().toISOString().slice(0, 7));
  protected readonly exportError = signal<string | null>(null);

  private readonly pageSize = 10;

  ngOnInit(): void {
    this.loadPage(0);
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

  protected selectType(type: TransactionEntryType | ''): void {
    this.selectedType.set(type);
    this.loadPage(0);
  }

  protected selectPeriod(preset: Exclude<PeriodPreset, 'custom'>): void {
    this.activePeriod.set(preset);
    if (!preset) {
      this.fromDate.set(null);
      this.toDate.set(null);
      this.fromPicker?.clear(false);
      this.toPicker?.clear(false);
      this.loadPage(0);
      return;
    }
    const now = new Date();
    const start = new Date(now);
    if (preset === 'today') {
      start.setHours(0, 0, 0, 0);
    } else if (preset === '7d') {
      start.setDate(start.getDate() - 7);
      start.setHours(0, 0, 0, 0);
    } else if (preset === '30d') {
      start.setDate(start.getDate() - 30);
      start.setHours(0, 0, 0, 0);
    } else if (preset === 'month') {
      start.setDate(1);
      start.setHours(0, 0, 0, 0);
    }
    this.fromDate.set(start);
    this.toDate.set(now);
    this.fromPicker?.setDate(start, false);
    this.toPicker?.setDate(now, false);
    this.loadPage(0);
  }

  protected applyFilters(): void {
    this.loadPage(0);
  }

  protected clearFilters(): void {
    this.selectedType.set('');
    this.activePeriod.set('');
    this.fromDate.set(null);
    this.toDate.set(null);
    this.fromPicker?.clear(false);
    this.toPicker?.clear(false);
    this.loadPage(0);
  }

  protected exportCsv(): void {
    this.exporting.set(true);
    this.exportError.set(null);
    const { from, to } = this.dateRange();
    this.api.exportTransactionsCsv({ type: this.selectedType(), from, to }).subscribe({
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
    this.api.downloadStatementPdf(month).subscribe({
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

  protected goToPage(nextPage: number): void {
    if (nextPage < 0 || nextPage >= this.totalPages()) {
      return;
    }
    this.loadPage(nextPage);
  }

  protected formatType(type: TransactionEntryType): string {
    switch (type) {
      case 'TOPUP':
        return 'Top Up';
      case 'TRANSFER_IN':
        return 'Received';
      case 'TRANSFER_OUT':
        return 'Sent';
      case 'REVERSAL_IN':
        return 'Refund';
      case 'REVERSAL_OUT':
        return 'Reversed';
    }
  }

  private dateRange(): { from?: string; to?: string } {
    return {
      from: this.fromDate()?.toISOString(),
      to: this.toDate()?.toISOString(),
    };
  }

  private loadPage(targetPage: number): void {
    this.loading.set(true);
    const { from, to } = this.dateRange();

    this.api
      .getTransactions({
        type: this.selectedType(),
        from,
        to,
        page: targetPage,
        size: this.pageSize,
      })
      .subscribe({
        next: (res) => {
          this.items.set(res.items);
          this.page.set(res.page);
          this.totalElements.set(res.totalElements);
          this.totalPages.set(res.totalPages);
          this.loading.set(false);
        },
        error: () => this.loading.set(false),
      });
  }
}
