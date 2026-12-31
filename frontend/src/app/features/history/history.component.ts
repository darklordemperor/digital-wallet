import {
  AfterViewInit,
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  OnDestroy,
  OnInit,
  WritableSignal,
  inject,
  signal,
  viewChild,
  effect,
} from '@angular/core';
import flatpickr from 'flatpickr';
import type { Instance as FlatpickrInstance } from 'flatpickr/dist/types/instance';
import { TransactionType } from '../../domain/entities/wallet/transaction.entity';
import { HistoryFilesFacade } from './data-access/history-files.facade';
import { ToastService } from '../../core/errors/toast.service';
import { HistoryFacade } from './data-access';

import { PeriodPreset, periodStart } from './domain/period';
import { saveFile } from '../../shared/files/save-file';
import { transactionTypeLabel } from '../../shared/transactions/transaction-type-label';
import { TransactionTableComponent } from './ui/transaction-table.component';

const FILTER_TYPES: readonly TransactionType[] = [
  'TOPUP',
  'TRANSFER_IN',
  'TRANSFER_OUT',
  'REVERSAL_IN',
  'REVERSAL_OUT',
  'BANK_OUT',
  'BANK_REFUND',
];

@Component({
  selector: 'app-history',
  imports: [TransactionTableComponent],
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
      <app-transaction-table
        class="block"
        [items]="items()"
        [loading]="loading()"
        [hasMore]="hasMore()"
        (loadMoreRequested)="loadMore()"
      />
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
    ...FILTER_TYPES.map((value) => ({ label: transactionTypeLabel(value), value })),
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
    this.fromPicker = this.createPicker(this.fromInput(), this.fromDate);
    this.toPicker = this.createPicker(this.toInput(), this.toDate);
  }

  private createPicker(
    input: ElementRef<HTMLInputElement> | undefined,
    chosen: WritableSignal<Date | null>,
  ): FlatpickrInstance | null {
    if (!input) {
      return null;
    }
    return flatpickr(input.nativeElement, {
      enableTime: true,
      time_24hr: true,
      monthSelectorType: 'static',
      dateFormat: 'Y-m-d H:i',
      allowInput: false,
      onChange: (dates) => {
        chosen.set(dates[0] ?? null);
        this.activePeriod.set(this.fromDate() || this.toDate() ? 'custom' : '');
      },
    });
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
      this.clearDates();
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
    this.clearDates();
    this.reload();
  }

  private clearDates(): void {
    this.fromDate.set(null);
    this.toDate.set(null);
    this.fromPicker?.clear(false);
    this.toPicker?.clear(false);
  }

  protected exportCsv(): void {
    this.exporting.set(true);
    this.exportError.set(null);
    const { from, to } = this.dateRange();
    this.data.exportTransactionsCsv({ type: this.selectedType(), from, to }).subscribe({
      next: (blob) => {
        saveFile(blob, `transactions-${new Date().toISOString().slice(0, 10)}.csv`);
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
        saveFile(blob, `statement-${month}.pdf`);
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
