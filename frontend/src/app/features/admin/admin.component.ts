import { DatePipe, DecimalPipe, JsonPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  AdminWallet,
  AuditLogEntry,
  ProblemDetail,
  WalletStatus,
} from '../../core/models/wallet.models';
import { AdminApiService } from '../../core/services/admin-api.service';

interface PendingStatusChange {
  wallet: AdminWallet;
  target: WalletStatus;
}

@Component({
  selector: 'app-admin',
  imports: [FormsModule, DecimalPipe, DatePipe, JsonPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="space-y-8">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">Admin Console</h1>
        <p class="text-sm text-slate-600">Freeze or unfreeze wallets and review the audit trail.</p>
      </div>

      <!-- Wallets -->
      <section
        class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden"
        aria-labelledby="wallets-heading"
      >
        <div class="p-4 sm:p-5 border-b border-slate-200 space-y-3">
          <h2 id="wallets-heading" class="text-lg font-semibold text-slate-900">Wallets</h2>
          <form class="flex flex-col sm:flex-row gap-2" (ngSubmit)="loadWallets(0)">
            <label for="wallet-email" class="sr-only">Search by email</label>
            <input
              id="wallet-email"
              name="email"
              type="search"
              placeholder="Search by email"
              [ngModel]="emailQuery()"
              (ngModelChange)="emailQuery.set($event)"
              class="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10"
            />
            <label for="wallet-status" class="sr-only">Filter by status</label>
            <select
              id="wallet-status"
              name="status"
              [ngModel]="statusFilter()"
              (ngModelChange)="statusFilter.set($event); loadWallets(0)"
              class="rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
            >
              <option value="">All statuses</option>
              <option value="ACTIVE">Active</option>
              <option value="FROZEN">Frozen</option>
            </select>
            <button
              type="submit"
              class="btn-wallet-primary rounded-xl py-2 px-4 text-sm font-semibold min-h-10 cursor-pointer"
            >
              Search
            </button>
          </form>
        </div>

        @if (pending(); as change) {
          <form
            class="p-4 sm:p-5 bg-amber-50 border-b border-amber-200 space-y-3"
            (ngSubmit)="confirmStatusChange()"
            aria-label="Confirm wallet status change"
          >
            <p class="text-sm text-slate-900">
              {{ change.target === 'FROZEN' ? 'Freeze' : 'Unfreeze' }} wallet of
              <span class="font-semibold">{{ change.wallet.email }}</span>?
              @if (change.target === 'FROZEN') {
                Top-ups and transfers in or out will be rejected.
              }
            </p>
            <label for="status-reason" class="block text-xs font-medium text-slate-700"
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
                {{ saving() ? 'Saving…' : 'Confirm' }}
              </button>
              <button
                type="button"
                (click)="cancelStatusChange()"
                class="rounded-xl border border-slate-300 bg-white py-2 px-4 text-sm font-medium text-slate-700 min-h-10 cursor-pointer"
              >
                Cancel
              </button>
            </div>
          </form>
        }

        @if (walletsLoading()) {
          <p class="p-6 text-sm text-slate-500">Loading wallets…</p>
        } @else if (wallets().length === 0) {
          <p class="p-6 text-sm text-slate-500">No wallets match your search.</p>
        } @else {
          <div class="overflow-x-auto">
            <table class="w-full text-sm">
              <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th scope="col" class="px-4 py-3">Owner</th>
                  <th scope="col" class="px-4 py-3 text-right">Balance</th>
                  <th scope="col" class="px-4 py-3">Status</th>
                  <th scope="col" class="px-4 py-3"><span class="sr-only">Action</span></th>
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
                      {{ w.balance | number: '1.2-2' }} {{ w.currency }}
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
                    <td class="px-4 py-3 text-right">
                      <button
                        type="button"
                        (click)="startStatusChange(w)"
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
        <div
          class="px-4 py-3 border-t border-slate-200 flex items-center justify-between text-xs text-slate-600"
        >
          <span>{{ walletsTotal() }} wallets</span>
          <div class="flex gap-2">
            <button
              type="button"
              (click)="loadWallets(walletsPage() - 1)"
              [disabled]="walletsPage() <= 0"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Prev
            </button>
            <button
              type="button"
              (click)="loadWallets(walletsPage() + 1)"
              [disabled]="walletsPage() + 1 >= walletsPages()"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Next
            </button>
          </div>
        </div>
      </section>

      <!-- Audit log -->
      <section
        class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden"
        aria-labelledby="audit-heading"
      >
        <div
          class="p-4 sm:p-5 border-b border-slate-200 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
        >
          <h2 id="audit-heading" class="text-lg font-semibold text-slate-900">Audit Log</h2>
          <label for="audit-action" class="sr-only">Filter by action</label>
          <select
            id="audit-action"
            [ngModel]="actionFilter()"
            (ngModelChange)="actionFilter.set($event); loadAuditLogs(0)"
            class="rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
          >
            <option value="">All actions</option>
            @for (a of auditActions; track a) {
              <option [value]="a">{{ a }}</option>
            }
          </select>
        </div>
        @if (auditLoading()) {
          <p class="p-6 text-sm text-slate-500">Loading audit log…</p>
        } @else if (auditLogs().length === 0) {
          <p class="p-6 text-sm text-slate-500">No audit entries.</p>
        } @else {
          <ul class="divide-y divide-slate-100">
            @for (log of auditLogs(); track log.id) {
              <li class="px-4 py-3 text-sm">
                <div class="flex flex-wrap items-baseline justify-between gap-2">
                  <span class="font-semibold text-slate-900">{{ log.action }}</span>
                  <time class="text-xs text-slate-500" [attr.datetime]="log.createdAt">{{
                    log.createdAt | date: 'medium'
                  }}</time>
                </div>
                <p class="text-xs text-slate-600">
                  by {{ log.actorEmail ?? 'system' }} · {{ log.entityType }}
                  <span class="font-mono">{{ log.entityId }}</span>
                </p>
                @if (hasMetadata(log)) {
                  <pre
                    class="mt-1 text-xs bg-slate-50 rounded-lg p-2 overflow-x-auto whitespace-pre-wrap break-all"
                    >{{ log.metadata | json }}</pre>
                }
              </li>
            }
          </ul>
        }
        <div
          class="px-4 py-3 border-t border-slate-200 flex items-center justify-between text-xs text-slate-600"
        >
          <span>{{ auditTotal() }} entries</span>
          <div class="flex gap-2">
            <button
              type="button"
              (click)="loadAuditLogs(auditPage() - 1)"
              [disabled]="auditPage() <= 0"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Prev
            </button>
            <button
              type="button"
              (click)="loadAuditLogs(auditPage() + 1)"
              [disabled]="auditPage() + 1 >= auditPages()"
              class="px-3 py-1.5 rounded-lg border border-slate-300 bg-white disabled:opacity-40 cursor-pointer"
            >
              Next
            </button>
          </div>
        </div>
      </section>
    </div>
  `,
})
export class AdminComponent implements OnInit {
  private readonly api = inject(AdminApiService);

  protected readonly auditActions = [
    'WALLET_FROZEN',
    'WALLET_UNFROZEN',
    'TRANSFER_COMPLETED',
    'TOPUP_COMPLETED',
    'USER_REGISTERED',
    'USER_LOGGED_OUT',
    'REFRESH_TOKEN_REUSE_DETECTED',
  ];

  protected readonly emailQuery = signal('');
  protected readonly statusFilter = signal<WalletStatus | ''>('');
  protected readonly wallets = signal<AdminWallet[]>([]);
  protected readonly walletsPage = signal(0);
  protected readonly walletsPages = signal(0);
  protected readonly walletsTotal = signal(0);
  protected readonly walletsLoading = signal(true);

  protected readonly pending = signal<PendingStatusChange | null>(null);
  protected readonly reason = signal('');
  protected readonly saving = signal(false);
  protected readonly actionError = signal<string | null>(null);

  protected readonly actionFilter = signal('');
  protected readonly auditLogs = signal<AuditLogEntry[]>([]);
  protected readonly auditPage = signal(0);
  protected readonly auditPages = signal(0);
  protected readonly auditTotal = signal(0);
  protected readonly auditLoading = signal(true);

  private readonly pageSize = 10;

  ngOnInit(): void {
    this.loadWallets(0);
    this.loadAuditLogs(0);
  }

  protected loadWallets(page: number): void {
    if (page < 0) {
      return;
    }
    this.walletsLoading.set(true);
    this.api
      .listWallets({
        email: this.emailQuery(),
        status: this.statusFilter(),
        page,
        size: this.pageSize,
      })
      .subscribe({
        next: (res) => {
          this.wallets.set(res.items);
          this.walletsPage.set(res.page);
          this.walletsPages.set(res.totalPages);
          this.walletsTotal.set(res.totalElements);
          this.walletsLoading.set(false);
        },
        error: () => this.walletsLoading.set(false),
      });
  }

  protected loadAuditLogs(page: number): void {
    if (page < 0) {
      return;
    }
    this.auditLoading.set(true);
    this.api.listAuditLogs({ action: this.actionFilter(), page, size: this.pageSize }).subscribe({
      next: (res) => {
        this.auditLogs.set(res.items);
        this.auditPage.set(res.page);
        this.auditPages.set(res.totalPages);
        this.auditTotal.set(res.totalElements);
        this.auditLoading.set(false);
      },
      error: () => this.auditLoading.set(false),
    });
  }

  protected startStatusChange(wallet: AdminWallet): void {
    this.pending.set({ wallet, target: wallet.status === 'FROZEN' ? 'ACTIVE' : 'FROZEN' });
    this.reason.set('');
    this.actionError.set(null);
  }

  protected cancelStatusChange(): void {
    this.pending.set(null);
  }

  protected confirmStatusChange(): void {
    const change = this.pending();
    if (!change || !this.reason().trim()) {
      return;
    }
    this.saving.set(true);
    this.api.changeWalletStatus(change.wallet.walletId, change.target, this.reason()).subscribe({
      next: (res) => {
        this.wallets.update((list) =>
          list.map((w) => (w.walletId === res.walletId ? { ...w, status: res.status } : w)),
        );
        this.pending.set(null);
        this.saving.set(false);
        this.loadAuditLogs(0);
      },
      error: (err: unknown) => {
        const problem =
          err instanceof HttpErrorResponse ? (err.error as ProblemDetail | null) : null;
        this.actionError.set(problem?.detail ?? 'Could not change the wallet status.');
        this.saving.set(false);
      },
    });
  }

  protected hasMetadata(log: AuditLogEntry): boolean {
    return !!log.metadata && Object.keys(log.metadata).length > 0;
  }
}
