import { ChangeDetectionStrategy, Component, input, model, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminWalletEntity } from '../../../domain/entities/admin/admin.entity';
import { WalletStatus } from '../../../domain/entities/wallet/wallet.entity';
import { ThbCurrencyPipe } from '../../../shared/money/thb-currency.pipe';
import { AdminPagerComponent } from './admin-pager.component';
import { SkeletonComponent } from '../../../shared/ui/skeleton.component';

export interface PendingStatusChange {
  wallet: AdminWalletEntity;
  target: WalletStatus;
}

/** Wallet search, freeze / unfreeze and daily-limit forms (state lives in AdminComponent). */
@Component({
  selector: 'app-admin-wallets',
  imports: [FormsModule, ThbCurrencyPipe, AdminPagerComponent, SkeletonComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden"
      aria-labelledby="wallets-heading"
    >
      <div class="p-4 sm:p-5 border-b border-slate-200 space-y-3">
        <h2
          id="wallets-heading"
          class="text-lg font-semibold text-slate-900"
          i18n="@@admin.wallets"
        >
          Wallets
        </h2>
        <form class="flex flex-col sm:flex-row gap-2" (ngSubmit)="pageRequested.emit(0)">
          <label for="wallet-email" class="sr-only" i18n="@@admin.search-by-email"
            >Search by email</label
          >
          <input
            id="wallet-email"
            name="email"
            type="search"
            placeholder="Search by email"
            i18n-placeholder="@@admin.search-by-email"
            [ngModel]="emailQuery()"
            (ngModelChange)="emailQuery.set($event)"
            class="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10"
          />
          <label for="wallet-status" class="sr-only" i18n="@@admin.filter-by-status"
            >Filter by status</label
          >
          <select
            id="wallet-status"
            name="status"
            [ngModel]="statusFilter()"
            (ngModelChange)="statusFilter.set($event); pageRequested.emit(0)"
            class="rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
          >
            <option value="" i18n="@@admin.all-statuses">All statuses</option>
            <option value="ACTIVE" i18n="@@admin.active">Active</option>
            <option value="FROZEN" i18n="@@admin.frozen">Frozen</option>
          </select>
          <button
            type="submit"
            class="btn-wallet-primary rounded-xl py-2 px-4 text-sm font-semibold min-h-10 cursor-pointer"
            i18n="@@admin.search"
          >
            Search
          </button>
        </form>
      </div>

      @if (pending(); as change) {
        <form
          class="p-4 sm:p-5 bg-amber-50 border-b border-amber-200 space-y-3"
          (ngSubmit)="confirmStatusChange.emit()"
          aria-label="Confirm wallet status change"
          i18n-aria-label="@@admin.confirm-wallet-status-change"
        >
          <p class="text-sm text-slate-900">
            {{ change.target === 'FROZEN' ? 'Freeze' : 'Unfreeze' }} wallet of
            <span class="font-semibold">{{ change.wallet.email }}</span>?
            @if (change.target === 'FROZEN') {
              <ng-container i18n="@@admin.top-ups-and-transfers-in-or"
                >Top-ups and transfers in or out will be rejected.</ng-container
              >
            }
          </p>
          <label
            for="status-reason"
            class="block text-xs font-medium text-slate-700"
            i18n="@@admin.reason-required-kept-in-the-audit"
            >Reason (required, kept in the audit log)</label
          >
          <input
            id="status-reason"
            name="reason"
            maxlength="255"
            required
            [ngModel]="reason()"
            (ngModelChange)="reason.set($event)"
            class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
          />
          @if (actionError()) {
            <p class="text-sm text-rose-600" role="alert">{{ actionError() }}</p>
          }
          <div class="flex gap-2">
            <button
              type="submit"
              [disabled]="!reason().trim() || saving()"
              class="btn-wallet-primary rounded-xl py-2 px-4 text-sm font-semibold min-h-10 cursor-pointer disabled:opacity-40"
            >
              @if (saving()) {
                <ng-container i18n="@@admin.saving">Saving…</ng-container>
              } @else {
                <ng-container i18n="@@admin.confirm">Confirm</ng-container>
              }
            </button>
            <button
              type="button"
              (click)="cancelStatusChange.emit()"
              class="rounded-xl border border-slate-300 bg-white py-2 px-4 text-sm font-medium text-slate-700 min-h-10 cursor-pointer"
              i18n="@@admin.cancel"
            >
              Cancel
            </button>
          </div>
        </form>
      }

      @if (pendingLimit(); as target) {
        <form
          class="p-4 sm:p-5 bg-sky-50 border-b border-sky-200 space-y-3"
          (ngSubmit)="confirmLimitChange.emit()"
          aria-label="Change daily transfer limit"
          i18n-aria-label="@@admin.change-daily-transfer-limit"
        >
          <p class="text-sm text-slate-900">
            <ng-container i18n="@@admin.daily-transfer-limit-for"
              >Daily transfer limit for</ng-container
            >
            <span class="font-semibold">{{ target.email }}</span>
            (leave empty to use the default)
          </p>
          <div class="grid gap-3 sm:grid-cols-2">
            <div>
              <label
                for="limit-amount"
                class="block text-xs font-medium text-slate-700"
                i18n="@@admin.limit-thb"
                >Limit (THB)</label
              >
              <input
                id="limit-amount"
                name="limitAmount"
                type="number"
                min="0.01"
                step="0.01"
                [ngModel]="limitAmount()"
                (ngModelChange)="limitAmount.set($event)"
                class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
              />
            </div>
            <div>
              <label
                for="limit-reason"
                class="block text-xs font-medium text-slate-700"
                i18n="@@admin.reason-required"
                >Reason (required)</label
              >
              <input
                id="limit-reason"
                name="limitReason"
                maxlength="255"
                required
                [ngModel]="limitReason()"
                (ngModelChange)="limitReason.set($event)"
                class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
              />
            </div>
          </div>
          @if (actionError()) {
            <p class="text-sm text-rose-600" role="alert">{{ actionError() }}</p>
          }
          <div class="flex gap-2">
            <button
              type="submit"
              [disabled]="!limitReason().trim() || saving()"
              class="btn-wallet-primary rounded-xl py-2 px-4 text-sm font-semibold min-h-10 cursor-pointer disabled:opacity-40"
            >
              @if (saving()) {
                <ng-container i18n="@@admin.saving">Saving…</ng-container>
              } @else {
                <ng-container i18n="@@admin.save-limit">Save limit</ng-container>
              }
            </button>
            <button
              type="button"
              (click)="cancelLimitChange.emit()"
              class="rounded-xl border border-slate-300 bg-white py-2 px-4 text-sm font-medium text-slate-700 min-h-10 cursor-pointer"
              i18n="@@admin.cancel"
            >
              Cancel
            </button>
          </div>
        </form>
      }

      @if (loading()) {
        <app-skeleton variant="table" [rows]="4" [columns]="5">
          <ng-container i18n="@@admin.loading-wallets">Loading wallets…</ng-container>
        </app-skeleton>
      } @else if (wallets().length === 0) {
        <p class="p-6 text-sm text-slate-500" i18n="@@admin.no-wallets-match-your-search">
          No wallets match your search.
        </p>
      } @else {
        <div class="overflow-x-auto">
          <table class="w-full text-sm">
            <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th scope="col" class="px-4 py-3" i18n="@@admin.owner">Owner</th>
                <th scope="col" class="px-4 py-3 text-right" i18n="@@admin.balance">Balance</th>
                <th scope="col" class="px-4 py-3" i18n="@@admin.status">Status</th>
                <th scope="col" class="px-4 py-3 text-right" i18n="@@admin.daily-limit">
                  Daily limit
                </th>
                <th scope="col" class="px-4 py-3">
                  <span class="sr-only" i18n="@@admin.action">Action</span>
                </th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              @for (w of wallets(); track w.walletId) {
                <tr>
                  <td class="px-4 py-3">
                    <p class="font-medium text-slate-900">{{ w.fullName }}</p>
                    <p class="text-xs text-slate-500">
                      {{ w.email }}
                      @if (w.role === 'ADMIN') {
                        <span class="ml-1 text-blue-700 font-semibold">ADMIN</span>
                      }
                    </p>
                  </td>
                  <td class="px-4 py-3 text-right font-money">
                    {{ w.balance | thbCurrency }}
                  </td>
                  <td class="px-4 py-3">
                    <span
                      [class]="
                        w.status === 'FROZEN'
                          ? 'bg-rose-50 text-rose-700 border-rose-200'
                          : 'bg-emerald-50 text-emerald-700 border-emerald-200'
                      "
                      class="inline-block rounded-full border px-2.5 py-0.5 text-xs font-semibold"
                      >{{ w.status }}</span
                    >
                  </td>
                  <td class="px-4 py-3 text-right font-money">
                    @if (w.dailyTransferLimit !== null) {
                      {{ w.dailyTransferLimit | thbCurrency: 'none' }}
                    } @else {
                      <span class="text-xs text-slate-500" i18n="@@admin.default">Default</span>
                    }
                  </td>
                  <td class="px-4 py-3 text-right whitespace-nowrap">
                    <button
                      type="button"
                      (click)="startLimitChange.emit(w)"
                      class="mr-2 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
                      i18n="@@admin.limit"
                    >
                      Limit
                    </button>
                    <button
                      type="button"
                      (click)="startStatusChange.emit(w)"
                      class="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
                    >
                      {{ w.status === 'FROZEN' ? 'Unfreeze' : 'Freeze' }}
                    </button>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
      <app-admin-pager
        [total]="total()"
        label="wallets"
        [page]="page()"
        [pages]="pages()"
        (pageRequested)="pageRequested.emit($event)"
      />
    </section>
  `,
})
export class AdminWalletsComponent {
  readonly wallets = input.required<readonly AdminWalletEntity[]>();
  readonly loading = input(false);
  readonly total = input(0);
  readonly page = input(0);
  readonly pages = input(0);
  readonly pending = input<PendingStatusChange | null>(null);
  readonly pendingLimit = input<AdminWalletEntity | null>(null);
  readonly saving = input(false);
  readonly actionError = input<string | null>(null);

  readonly emailQuery = model('');
  readonly statusFilter = model<WalletStatus | ''>('');
  readonly reason = model('');
  readonly limitAmount = model<number | string | null>(null);
  readonly limitReason = model('');

  readonly pageRequested = output<number>();
  readonly startStatusChange = output<AdminWalletEntity>();
  readonly confirmStatusChange = output<void>();
  readonly cancelStatusChange = output<void>();
  readonly startLimitChange = output<AdminWalletEntity>();
  readonly confirmLimitChange = output<void>();
  readonly cancelLimitChange = output<void>();
}
