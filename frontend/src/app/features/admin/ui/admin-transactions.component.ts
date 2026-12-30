import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, model, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminTransactionEntity } from '../../../domain/entities/admin/admin.entity';
import { ThbCurrencyPipe } from '../../../shared/money/thb-currency.pipe';
import { AdminPagerComponent } from './admin-pager.component';
import { AdminReversalFormComponent } from './admin-reversal-form.component';
import { SkeletonComponent } from '../../../shared/ui/skeleton.component';

/** Monitor of every customer's ledger entries, with a Reverse action on completed transfers. */
@Component({
  selector: 'app-admin-transactions',
  imports: [
    FormsModule,
    DatePipe,
    ThbCurrencyPipe,
    AdminPagerComponent,
    AdminReversalFormComponent,
    SkeletonComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
      <div
        class="p-4 sm:p-5 border-b border-slate-200 flex flex-col sm:flex-row gap-3 sm:items-end"
      >
        <div class="flex-1">
          <label
            for="admin-tx-email"
            class="block text-xs font-medium text-slate-700 mb-1"
            i18n="@@admin.monitor-user-transactions-email"
          >
            Monitor user transactions (email)
          </label>
          <input
            id="admin-tx-email"
            type="search"
            placeholder="alice@wallet.demo"
            i18n-placeholder="@@admin.alice-wallet-demo"
            [ngModel]="emailQuery()"
            (ngModelChange)="emailQuery.set($event)"
            (keyup.enter)="pageRequested.emit(0)"
            class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
          />
        </div>
        <div>
          <label
            for="admin-tx-type"
            class="block text-xs font-medium text-slate-700 mb-1"
            i18n="@@admin.type"
          >
            Type
          </label>
          <select
            id="admin-tx-type"
            [ngModel]="typeFilter()"
            (ngModelChange)="typeFilter.set($event); pageRequested.emit(0)"
            class="rounded-xl border border-slate-300 px-3 py-2 text-sm bg-white"
          >
            <option value="" i18n="@@admin.all-types">All types</option>
            <option value="TOPUP" i18n="@@admin.top-up">Top Up</option>
            <option value="TRANSFER_OUT" i18n="@@admin.transfer-out">Transfer Out</option>
            <option value="TRANSFER_IN" i18n="@@admin.transfer-in">Transfer In</option>
            <option value="REVERSAL_IN" i18n="@@admin.reversal-in">Reversal In</option>
            <option value="REVERSAL_OUT" i18n="@@admin.reversal-out">Reversal Out</option>
            <option value="BANK_OUT" i18n="@@admin.bank-out">To Another Bank</option>
            <option value="BANK_REFUND" i18n="@@admin.bank-refund">Bank Refund</option>
          </select>
        </div>
        <button
          type="button"
          (click)="pageRequested.emit(0)"
          class="btn-wallet-primary rounded-xl px-4 py-2 text-sm font-semibold cursor-pointer"
          i18n="@@admin.search"
        >
          Search
        </button>
      </div>

      @if (loading()) {
        <app-skeleton variant="table" [rows]="4" [columns]="5">
          <ng-container i18n="@@admin.loading-transactions">Loading transactions…</ng-container>
        </app-skeleton>
      } @else if (transactions().length === 0) {
        <p class="p-6 text-sm text-slate-500" i18n="@@admin.no-transactions-match-your-filter">
          No transactions match your filter.
        </p>
      } @else {
        <div class="overflow-x-auto">
          <table class="w-full text-sm">
            <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th scope="col" class="px-4 py-3" i18n="@@admin.time">Time</th>
                <th scope="col" class="px-4 py-3" i18n="@@admin.user-counterparty">
                  User / Counterparty
                </th>
                <th scope="col" class="px-4 py-3" i18n="@@admin.type">Type</th>
                <th scope="col" class="px-4 py-3 text-right" i18n="@@admin.amount">Amount</th>
                <th scope="col" class="px-4 py-3 text-right" i18n="@@admin.action">Action</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              @for (tx of transactions(); track tx.entryId) {
                <tr>
                  <td class="px-4 py-3 text-xs text-slate-500 whitespace-nowrap">
                    {{ tx.createdAt | date: 'short' }}
                  </td>
                  <td class="px-4 py-3">
                    <p class="font-medium text-slate-900">{{ tx.userEmail }}</p>
                    @if (tx.counterpartyEmail) {
                      <p class="text-xs text-slate-500">
                        {{ tx.direction === 'DEBIT' ? '→' : '←' }} {{ tx.counterpartyEmail }}
                      </p>
                    }
                    @if (tx.note) {
                      <p class="text-xs text-slate-500 truncate max-w-xs">{{ tx.note }}</p>
                    }
                  </td>
                  <td class="px-4 py-3 whitespace-nowrap">
                    <span
                      class="inline-block rounded-full border border-slate-200 bg-slate-50 px-2.5 py-0.5 text-xs font-medium text-slate-700"
                    >
                      {{ tx.entryType }}
                    </span>
                    @if (tx.transferStatus === 'REVERSED') {
                      <span class="ml-1 text-xs font-semibold text-amber-700">REVERSED</span>
                    }
                  </td>
                  <td
                    [class]="tx.direction === 'CREDIT' ? 'text-emerald-700' : 'text-rose-600'"
                    class="px-4 py-3 text-right font-money font-semibold whitespace-nowrap"
                  >
                    {{ tx.direction === 'CREDIT' ? '+' : '-' }}{{ tx.amount | thbCurrency: 'none' }}
                  </td>
                  <td class="px-4 py-3 text-right whitespace-nowrap">
                    @if (canReverse(tx)) {
                      <button
                        type="button"
                        (click)="reversalRequested.emit(tx.referenceId)"
                        class="rounded-lg border border-amber-300 bg-amber-50 px-2.5 py-1 text-xs font-medium text-amber-800 hover:bg-amber-100 cursor-pointer"
                        i18n="@@admin.reverse"
                      >
                        Reverse
                      </button>
                    }
                  </td>
                </tr>
                @if (canReverse(tx) && reversalTarget() === tx.referenceId) {
                  <tr>
                    <td colspan="5" class="px-4 py-3 bg-slate-50">
                      <app-admin-reversal-form
                        [(reason)]="reversalReason"
                        [saving]="saving()"
                        [error]="reversalError()"
                        (confirmed)="confirmReversal.emit()"
                        (cancelled)="cancelReversal.emit()"
                      />
                    </td>
                  </tr>
                }
              }
            </tbody>
          </table>
        </div>
      }

      <app-admin-pager
        [total]="total()"
        label="transactions"
        [page]="page()"
        [pages]="pages()"
        (pageRequested)="pageRequested.emit($event)"
      />
    </section>
  `,
})
export class AdminTransactionsComponent {
  readonly transactions = input.required<readonly AdminTransactionEntity[]>();
  readonly loading = input(false);
  readonly total = input(0);
  readonly page = input(0);
  readonly pages = input(0);
  readonly saving = input(false);
  /** Transfer id whose reversal form is open in this table. */
  readonly reversalTarget = input<string | null>(null);
  readonly reversalError = input<string | null>(null);

  readonly emailQuery = model('');
  readonly typeFilter = model('');
  readonly reversalReason = model('');

  readonly pageRequested = output<number>();
  /** Transfer id of a completed TRANSFER_OUT the admin wants to reverse. */
  readonly reversalRequested = output<string>();
  readonly confirmReversal = output<void>();
  readonly cancelReversal = output<void>();

  protected canReverse(tx: AdminTransactionEntity): boolean {
    return tx.entryType === 'TRANSFER_OUT' && tx.transferStatus === 'COMPLETED';
  }
}
