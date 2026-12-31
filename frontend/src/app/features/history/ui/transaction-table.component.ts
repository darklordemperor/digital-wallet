import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TransactionEntity } from '../../../domain/entities/wallet/transaction.entity';
import { ThbCurrencyPipe } from '../../../shared/money/thb-currency.pipe';
import { transactionTypeLabel } from '../../../shared/transactions/transaction-type-label';
import { SkeletonComponent } from '../../../shared/ui/skeleton.component';

/** The found transactions: a table on wide screens, cards on phones, and "Load more". */
@Component({
  selector: 'app-transaction-table',
  imports: [ThbCurrencyPipe, DatePipe, RouterLink, SkeletonComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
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
                      {{ typeLabel(tx.entryType) }}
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
                    {{ tx.direction === 'CREDIT' ? '+' : '-' }}{{ tx.amount | thbCurrency: 'none' }}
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
                  {{ typeLabel(tx.entryType) }}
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
            (click)="loadMoreRequested.emit()"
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
  `,
})
export class TransactionTableComponent {
  readonly items = input.required<readonly TransactionEntity[]>();
  readonly loading = input(false);
  readonly hasMore = input(false);

  readonly loadMoreRequested = output<void>();

  protected readonly typeLabel = transactionTypeLabel;
  protected readonly walletTopUpLabel = $localize`:@@history.wallet-top-up:Wallet Top Up`;
}
