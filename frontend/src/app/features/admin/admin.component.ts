import { problemOf } from '../../core/errors/http-error';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import {
  AdminTransactionEntity,
  AdminWalletEntity,
  AuditLogEntity,
  ReconciliationReportEntity,
  RiskAlertEntity,
  WebhookDeliveryEntity,
} from '../../domain/entities/admin/admin.entity';
import { WalletStatus } from '../../domain/entities/wallet/wallet.entity';
import { AdminFacade } from './data-access/admin.facade';
import { parseDailyLimit, toggledWalletStatus } from './domain/admin-rules';
import { ToastService } from '../../core/errors/toast.service';
import { StatementJobsComponent } from './statement-jobs.component';
import { AdminAuditLogComponent } from './ui/admin-audit-log.component';
import { AdminReconciliationComponent } from './ui/admin-reconciliation.component';
import { AdminRiskAlertsComponent } from './ui/admin-risk-alerts.component';
import { AdminTransactionsComponent } from './ui/admin-transactions.component';
import { AdminWalletsComponent, PendingStatusChange } from './ui/admin-wallets.component';
import { AdminWebhooksComponent } from './ui/admin-webhooks.component';

/** The same transfer can be on screen in both lists; the form opens only in the one that was used. */
type ReversalList = 'transactions' | 'audit-log';

interface PendingReversal {
  transferId: string;
  openedFrom: ReversalList;
}

@Component({
  selector: 'app-admin',
  imports: [
    AdminReconciliationComponent,
    AdminWalletsComponent,
    AdminTransactionsComponent,
    AdminRiskAlertsComponent,
    AdminWebhooksComponent,
    AdminAuditLogComponent,
    StatementJobsComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="space-y-8">
      <div>
        <h1 class="text-2xl font-bold text-slate-900" i18n="@@admin.admin-console">
          Admin Console
        </h1>
        <p
          class="text-sm text-slate-600"
          i18n="@@admin.monitor-customer-wallets-inspect-all-transaction"
        >
          Monitor customer wallets, inspect all transaction flows, and review the audit trail.
        </p>
      </div>

      <app-admin-reconciliation
        [report]="reconciliation()"
        [running]="reconciling()"
        (run)="runReconciliation()"
      />

      <app-admin-wallets
        [wallets]="wallets()"
        [loading]="walletsLoading()"
        [total]="walletsTotal()"
        [page]="walletsPage()"
        [pages]="walletsPages()"
        [pending]="pending()"
        [pendingLimit]="pendingLimit()"
        [saving]="saving()"
        [actionError]="actionError()"
        [(emailQuery)]="emailQuery"
        [(statusFilter)]="statusFilter"
        [(reason)]="reason"
        [(limitAmount)]="limitAmount"
        [(limitReason)]="limitReason"
        (pageRequested)="loadWallets($event)"
        (startStatusChange)="startStatusChange($event)"
        (confirmStatusChange)="confirmStatusChange()"
        (cancelStatusChange)="cancelStatusChange()"
        (startLimitChange)="startLimitChange($event)"
        (confirmLimitChange)="confirmLimitChange()"
        (cancelLimitChange)="pendingLimit.set(null)"
      />

      <app-admin-transactions
        [transactions]="transactions()"
        [loading]="txLoading()"
        [total]="txTotal()"
        [page]="txPage()"
        [pages]="txPages()"
        [(emailQuery)]="txEmailQuery"
        [(typeFilter)]="txTypeFilter"
        (pageRequested)="loadTransactions($event)"
        [saving]="saving()"
        [reversalTarget]="reversalTargetIn('transactions')"
        [reversalError]="reversalError()"
        [(reversalReason)]="reversalReason"
        (reversalRequested)="startReversal($event, 'transactions')"
        (confirmReversal)="confirmReversal()"
        (cancelReversal)="reversal.set(null)"
      />

      <app-admin-risk-alerts
        [alerts]="riskAlerts()"
        [loading]="riskLoading()"
        [total]="riskTotal()"
        [page]="riskPage()"
        [pages]="riskPages()"
        [saving]="saving()"
        [(statusFilter)]="riskStatusFilter"
        (pageRequested)="loadRiskAlerts($event)"
        (freezeWallet)="freezeFromAlert($event)"
        (dismissAlert)="dismissAlert($event)"
      />

      <app-admin-webhooks
        [webhooks]="webhooks()"
        [loading]="webhooksLoading()"
        [total]="webhookTotal()"
        [page]="webhookPage()"
        [pages]="webhookPages()"
        [retryingId]="retryingWebhookId()"
        (pageRequested)="loadWebhooks($event)"
        (retry)="retryWebhook($event)"
      />

      <app-admin-audit-log
        [logs]="auditLogs()"
        [actions]="auditActions"
        [loading]="auditLoading()"
        [total]="auditTotal()"
        [page]="auditPage()"
        [pages]="auditPages()"
        [saving]="saving()"
        [reversalTarget]="reversalTargetIn('audit-log')"
        [reversalError]="reversalError()"
        [(actionFilter)]="actionFilter"
        [(reversalReason)]="reversalReason"
        (pageRequested)="loadAuditLogs($event)"
        (startReversal)="startReversal($event, 'audit-log')"
        (confirmReversal)="confirmReversal()"
        (cancelReversal)="reversal.set(null)"
      />
      <app-statement-jobs />
    </div>
  `,
})
export class AdminComponent implements OnInit {
  private readonly data = inject(AdminFacade);
  private readonly toasts = inject(ToastService);

  protected readonly auditActions: readonly string[] = [
    'WALLET_FROZEN',
    'WALLET_UNFROZEN',
    'TRANSFER_COMPLETED',
    'TOPUP_COMPLETED',
    'USER_REGISTERED',
    'USER_LOGGED_OUT',
    'REFRESH_TOKEN_REUSE_DETECTED',
    'WALLET_DAILY_LIMIT_CHANGED',
    'LOGIN_FAILED',
    'ACCOUNT_LOCKED',
    'PASSWORD_CHANGED',
    'TRANSFER_REVERSED',
    'PAYMENT_ALIAS_LINKED',
  ];

  protected readonly emailQuery = signal('');
  protected readonly statusFilter = signal<WalletStatus | ''>('');
  protected readonly wallets = signal<readonly AdminWalletEntity[]>([]);
  protected readonly walletsPage = signal(0);
  protected readonly walletsPages = signal(0);
  protected readonly walletsTotal = signal(0);
  protected readonly walletsLoading = signal(true);

  protected readonly pending = signal<PendingStatusChange | null>(null);
  protected readonly reason = signal('');
  protected readonly saving = signal(false);
  protected readonly actionError = signal<string | null>(null);

  protected readonly reversal = signal<PendingReversal | null>(null);
  protected readonly reversalReason = signal('');

  protected readonly txEmailQuery = signal('');
  protected readonly txTypeFilter = signal('');
  protected readonly transactions = signal<readonly AdminTransactionEntity[]>([]);
  protected readonly txPage = signal(0);
  protected readonly txPages = signal(0);
  protected readonly txTotal = signal(0);
  protected readonly txLoading = signal(false);
  protected readonly reversalError = signal<string | null>(null);
  private reversalKey = '';

  protected readonly reconciliation = signal<ReconciliationReportEntity | null>(null);
  protected readonly reconciling = signal(false);

  protected readonly pendingLimit = signal<AdminWalletEntity | null>(null);
  protected readonly limitAmount = signal<number | string | null>(null);
  protected readonly limitReason = signal('');

  protected readonly actionFilter = signal('');
  protected readonly auditLogs = signal<readonly AuditLogEntity[]>([]);
  protected readonly auditPage = signal(0);
  protected readonly auditPages = signal(0);
  protected readonly auditTotal = signal(0);
  protected readonly auditLoading = signal(true);

  protected readonly riskStatusFilter = signal('OPEN');
  protected readonly riskAlerts = signal<readonly RiskAlertEntity[]>([]);
  protected readonly riskPage = signal(0);
  protected readonly riskPages = signal(0);
  protected readonly riskTotal = signal(0);
  protected readonly riskLoading = signal(false);

  protected readonly webhooks = signal<readonly WebhookDeliveryEntity[]>([]);
  protected readonly webhookPage = signal(0);
  protected readonly webhookPages = signal(0);
  protected readonly webhookTotal = signal(0);
  protected readonly webhooksLoading = signal(false);
  protected readonly retryingWebhookId = signal<string | null>(null);

  private readonly pageSize = 10;

  ngOnInit(): void {
    this.loadWallets(0);
    this.loadTransactions(0);
    this.loadRiskAlerts(0);
    this.loadWebhooks(0);
    this.loadAuditLogs(0);
  }

  protected loadRiskAlerts(page: number): void {
    if (page < 0) {
      return;
    }
    this.riskLoading.set(true);
    this.data
      .listRiskAlerts({ status: this.riskStatusFilter(), page, size: this.pageSize })
      .subscribe({
        next: (res) => {
          this.riskAlerts.set(res.items);
          this.riskPage.set(res.page);
          this.riskPages.set(res.totalPages);
          this.riskTotal.set(res.totalElements);
          this.riskLoading.set(false);
        },
        error: (err: unknown) => {
          this.riskLoading.set(false);
          this.toasts.reportUnlessGlobal(err, 'Could not load risk alerts.');
        },
      });
  }

  protected dismissAlert(alertId: string): void {
    this.saving.set(true);
    this.data.dismissRiskAlert(alertId).subscribe({
      next: () => {
        this.saving.set(false);
        this.loadRiskAlerts(this.riskPage());
        this.loadAuditLogs(0);
      },
      error: (err: unknown) => {
        this.saving.set(false);
        this.toasts.reportUnlessGlobal(err, 'Could not update the risk alert.');
      },
    });
  }

  protected freezeFromAlert(alertId: string): void {
    this.saving.set(true);
    this.data.freezeFromRiskAlert(alertId).subscribe({
      next: () => {
        this.saving.set(false);
        this.loadRiskAlerts(this.riskPage());
        this.loadWallets(this.walletsPage());
        this.loadAuditLogs(0);
      },
      error: (err: unknown) => {
        this.saving.set(false);
        this.toasts.reportUnlessGlobal(err, 'Could not update the risk alert.');
      },
    });
  }

  protected loadWebhooks(page: number): void {
    if (page < 0) {
      return;
    }
    this.webhooksLoading.set(true);
    this.data.listWebhooks(page, this.pageSize).subscribe({
      next: (res) => {
        this.webhooks.set(res.items);
        this.webhookPage.set(res.page);
        this.webhookPages.set(res.totalPages);
        this.webhookTotal.set(res.totalElements);
        this.webhooksLoading.set(false);
      },
      error: (err: unknown) => {
        this.webhooksLoading.set(false);
        this.toasts.reportUnlessGlobal(err, 'Could not load webhook deliveries.');
      },
    });
  }

  protected retryWebhook(deliveryId: string): void {
    this.retryingWebhookId.set(deliveryId);
    this.data.retryWebhook(deliveryId).subscribe({
      next: (updated) => {
        this.webhooks.update((list) => list.map((w) => (w.id === updated.id ? updated : w)));
        this.retryingWebhookId.set(null);
      },
      error: (err: unknown) => {
        this.retryingWebhookId.set(null);
        this.toasts.reportUnlessGlobal(err, 'Could not replay the webhook.');
      },
    });
  }

  protected loadTransactions(page: number): void {
    if (page < 0) {
      return;
    }
    this.txLoading.set(true);
    this.data
      .listTransactions({
        email: this.txEmailQuery(),
        type: this.txTypeFilter(),
        page,
        size: this.pageSize,
      })
      .subscribe({
        next: (res) => {
          this.transactions.set(res.items);
          this.txPage.set(res.page);
          this.txPages.set(res.totalPages);
          this.txTotal.set(res.totalElements);
          this.txLoading.set(false);
        },
        error: (err: unknown) => {
          this.txLoading.set(false);
          this.toasts.reportUnlessGlobal(err, 'Could not load transactions.');
        },
      });
  }

  protected loadWallets(page: number): void {
    if (page < 0) {
      return;
    }
    this.walletsLoading.set(true);
    this.data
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
        error: (err: unknown) => {
          this.walletsLoading.set(false);
          this.toasts.reportUnlessGlobal(err, 'Could not load wallets.');
        },
      });
  }

  protected loadAuditLogs(page: number): void {
    if (page < 0) {
      return;
    }
    this.auditLoading.set(true);
    this.data.listAuditLogs({ action: this.actionFilter(), page, size: this.pageSize }).subscribe({
      next: (res) => {
        this.auditLogs.set(res.items);
        this.auditPage.set(res.page);
        this.auditPages.set(res.totalPages);
        this.auditTotal.set(res.totalElements);
        this.auditLoading.set(false);
      },
      error: (err: unknown) => {
        this.auditLoading.set(false);
        this.toasts.reportUnlessGlobal(err, 'Could not load the audit log.');
      },
    });
  }

  protected startStatusChange(wallet: AdminWalletEntity): void {
    this.pendingLimit.set(null);
    this.pending.set({ wallet, target: toggledWalletStatus(wallet.status) });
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
    this.data.changeWalletStatus(change.wallet.walletId, change.target, this.reason()).subscribe({
      next: (res) => {
        this.wallets.update((list) =>
          list.map((w) => (w.walletId === res.walletId ? { ...w, status: res.status } : w)),
        );
        this.pending.set(null);
        this.saving.set(false);
        this.loadAuditLogs(0);
      },
      error: (err: unknown) => {
        const problem = problemOf(err);
        this.actionError.set(problem?.detail ?? 'Could not change the wallet status.');
        this.saving.set(false);
      },
    });
  }

  protected reversalTargetIn(list: ReversalList): string | null {
    const reversal = this.reversal();
    return reversal?.openedFrom === list ? reversal.transferId : null;
  }

  protected startReversal(transferId: string, openedFrom: ReversalList): void {
    this.reversal.set({ transferId, openedFrom });
    this.reversalReason.set('');
    this.reversalError.set(null);
    // One key per reversal attempt, reused on retry, so a double submit cannot reverse twice.
    this.reversalKey = `rev-${crypto.randomUUID()}`;
  }

  protected confirmReversal(): void {
    const transferId = this.reversal()?.transferId;
    if (!transferId || !this.reversalReason().trim()) {
      return;
    }
    this.saving.set(true);
    this.reversalError.set(null);
    this.data.reverseTransfer(transferId, this.reversalReason(), this.reversalKey).subscribe({
      next: () => {
        this.saving.set(false);
        this.reversal.set(null);
        this.loadTransactions(this.txPage());
        this.loadAuditLogs(0);
        this.loadWallets(this.walletsPage());
      },
      error: (err: unknown) => {
        const problem = problemOf(err);
        this.reversalError.set(problem?.detail ?? 'Could not reverse the transfer.');
        this.saving.set(false);
      },
    });
  }

  protected runReconciliation(): void {
    this.reconciling.set(true);
    this.data.runReconciliation().subscribe({
      next: (report) => {
        this.reconciliation.set(report);
        this.reconciling.set(false);
      },
      error: (err: unknown) => {
        this.reconciling.set(false);
        this.toasts.reportUnlessGlobal(err, 'Could not run the reconciliation check.');
      },
    });
  }

  protected startLimitChange(wallet: AdminWalletEntity): void {
    this.pending.set(null);
    this.pendingLimit.set(wallet);
    this.limitAmount.set(wallet.dailyTransferLimit);
    this.limitReason.set('');
    this.actionError.set(null);
  }

  protected confirmLimitChange(): void {
    const wallet = this.pendingLimit();
    if (!wallet || !this.limitReason().trim()) {
      return;
    }
    const parsed = parseDailyLimit(this.limitAmount());
    if (!parsed.ok) {
      this.actionError.set(parsed.error);
      return;
    }
    this.saving.set(true);
    this.data.changeDailyLimit(wallet.walletId, parsed.limit, this.limitReason()).subscribe({
      next: (res) => {
        const stored = res.customLimit ? res.dailyLimit : null;
        this.wallets.update((list) =>
          list.map((w) =>
            w.walletId === wallet.walletId ? { ...w, dailyTransferLimit: stored } : w,
          ),
        );
        this.pendingLimit.set(null);
        this.saving.set(false);
        this.loadAuditLogs(0);
      },
      error: (err: unknown) => {
        const problem = problemOf(err);
        this.actionError.set(problem?.detail ?? 'Could not change the daily limit.');
        this.saving.set(false);
      },
    });
  }
}
