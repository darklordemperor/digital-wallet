import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TransactionEntryType, TransactionItem } from '../../core/models/wallet.models';
import { WalletApiService } from '../../core/services/wallet-api.service';

@Component({
  selector: 'app-history',
  imports: [FormsModule, DecimalPipe, DatePipe],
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

        <div class="grid grid-cols-1 sm:grid-cols-3 gap-3 items-end">
          <div>
            <label for="filter-from" class="block text-xs font-medium text-slate-700 mb-1">
              From date
            </label>
            <input
              id="filter-from"
              type="date"
              [ngModel]="fromDate()"
              (ngModelChange)="fromDate.set($event)"
              class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
          </div>
          <div>
            <label for="filter-to" class="block text-xs font-medium text-slate-700 mb-1">
              To date
            </label>
            <input
              id="filter-to"
              type="date"
              [ngModel]="toDate()"
              (ngModelChange)="toDate.set($event)"
              class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
          </div>
          <div class="flex gap-2">
            <button
              type="button"
              (click)="applyFilters()"
              class="flex-1 btn-wallet-primary rounded-xl py-2.5 px-4 text-sm font-semibold min-h-10 cursor-pointer"
            >
              Apply
            </button>
            <button
              type="button"
              (click)="clearFilters()"
              class="rounded-xl border border-slate-300 bg-white py-2.5 px-3.5 text-sm font-medium text-slate-700 hover:bg-slate-50 min-h-10 cursor-pointer"
            >
              Reset
            </button>
            <button
              type="button"
              (click)="exportCsv()"
              [disabled]="exporting()"
              aria-label="Export filtered transactions as CSV"
              class="rounded-xl border border-slate-300 bg-white py-2.5 px-3.5 text-sm font-medium text-slate-700 hover:bg-slate-50 min-h-10 cursor-pointer disabled:opacity-40"
            >
              {{ exporting() ? 'Exporting…' : 'Export CSV' }}
            </button>
          </div>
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
export class HistoryComponent implements OnInit {
  private readonly api = inject(WalletApiService);

  protected readonly typeOptions: { label: string; value: TransactionEntryType | '' }[] = [
    { label: 'All', value: '' },
    { label: 'Top Up', value: 'TOPUP' },
    { label: 'Received', value: 'TRANSFER_IN' },
    { label: 'Sent', value: 'TRANSFER_OUT' },
  ];

  protected readonly selectedType = signal<TransactionEntryType | ''>('');
  protected readonly fromDate = signal('');
  protected readonly toDate = signal('');
  protected readonly items = signal<TransactionItem[]>([]);
  protected readonly page = signal(0);
  protected readonly totalElements = signal(0);
  protected readonly totalPages = signal(0);
  protected readonly loading = signal(true);
  protected readonly exporting = signal(false);
  protected readonly exportError = signal<string | null>(null);

  private readonly pageSize = 10;

  ngOnInit(): void {
    this.loadPage(0);
  }

  protected selectType(type: TransactionEntryType | ''): void {
    this.selectedType.set(type);
    this.loadPage(0);
  }

  protected applyFilters(): void {
    this.loadPage(0);
  }

  protected clearFilters(): void {
    this.selectedType.set('');
    this.fromDate.set('');
    this.toDate.set('');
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
    }
  }

  private dateRange(): { from?: string; to?: string } {
    return {
      from: this.fromDate() ? `${this.fromDate()}T00:00:00Z` : undefined,
      to: this.toDate() ? `${this.toDate()}T23:59:59.999Z` : undefined,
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
