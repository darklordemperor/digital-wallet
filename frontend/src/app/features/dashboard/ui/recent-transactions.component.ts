import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TransactionEntity } from '../../../domain/entities/wallet/transaction.entity';
import { ThbCurrencyPipe } from '../../../shared/money/thb-currency.pipe';
import { transactionTypeLabel } from '../../../shared/transactions/transaction-type-label';
import { SkeletonComponent } from '../../../shared/ui/skeleton.component';

/** The latest transactions, with a link to the full history. */
@Component({
  selector: 'app-recent-transactions',
  imports: [DatePipe, RouterLink, SkeletonComponent, ThbCurrencyPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
      <div class="px-6 py-4 border-b border-slate-200 flex items-center justify-between">
        <h2 class="text-base font-semibold text-slate-900" i18n="@@dashboard.recent-transactions">
          Recent Transactions
        </h2>
        <a
          routerLink="/history"
          class="text-sm font-semibold text-blue-700 hover:underline"
          i18n="@@dashboard.view-all"
        >
          View all
        </a>
      </div>

      @if (loading()) {
        <app-skeleton variant="list" [rows]="3" [padded]="true" />
      } @else if (transactions().length === 0) {
        <div
          class="p-8 text-center text-sm text-slate-500"
          i18n="@@dashboard.no-transactions-yet-top-up-your"
        >
          No transactions yet. Top up your wallet to get started.
        </div>
      } @else {
        <ul class="divide-y divide-slate-100">
          @for (tx of transactions(); track tx.id) {
            <li class="px-6 py-4 flex items-center justify-between gap-4">
              <div class="min-w-0">
                <div class="flex items-center gap-2">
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
                  <span class="text-xs text-slate-500">
                    {{ tx.createdAt | date: 'medium' }}
                  </span>
                </div>
                @if (tx.counterpartyEmail) {
                  <p class="text-sm text-slate-800 truncate mt-1">
                    @if (tx.direction === 'CREDIT') {
                      <ng-container i18n="@@dashboard.from-counterparty"
                        >From {{ tx.counterpartyEmail }}</ng-container
                      >
                    } @else {
                      <ng-container i18n="@@dashboard.to-counterparty"
                        >To {{ tx.counterpartyEmail }}</ng-container
                      >
                    }
                  </p>
                }
                @if (tx.note) {
                  <p class="text-xs text-slate-500 truncate mt-0.5">{{ tx.note }}</p>
                }
              </div>

              <div class="text-right shrink-0">
                <p
                  [class]="tx.direction === 'CREDIT' ? 'text-emerald-700' : 'text-red-600'"
                  class="font-money text-sm sm:text-base font-semibold"
                >
                  {{ tx.direction === 'CREDIT' ? '+' : '-' }}{{ tx.amount | thbCurrency: 'none' }}
                </p>
                <p class="font-money text-xs text-slate-500">
                  <ng-container i18n="@@dashboard.bal"
                    >Bal: {{ tx.balanceAfter | thbCurrency: 'none' }}</ng-container
                  >
                </p>
              </div>
            </li>
          }
        </ul>
      }
    </section>
  `,
})
export class RecentTransactionsComponent {
  readonly transactions = input.required<readonly TransactionEntity[]>();
  readonly loading = input(false);

  protected readonly typeLabel = transactionTypeLabel;
}
