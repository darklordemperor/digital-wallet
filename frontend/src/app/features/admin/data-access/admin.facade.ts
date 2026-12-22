import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AdminTransactionEntity,
  AdminTransactionQuery,
  AdminWalletEntity,
  AdminWalletQuery,
  AuditLogEntity,
  AuditLogQuery,
  ReconciliationReportEntity,
  ReversalResultEntity,
  RiskAlertEntity,
  RiskAlertQuery,
  StatementJobRunEntity,
  WalletStatusChangeEntity,
  WebhookDeliveryEntity,
} from '../../../domain/entities/admin/admin.entity';
import { DailyLimitEntity, WalletStatus } from '../../../domain/entities/wallet/wallet.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { PageEntity } from '../../../domain/shared/page.entity';
import { ChangeDailyLimitUseCase } from '../../../domain/usecases/admin/change-daily-limit.use-case';
import { ChangeWalletStatusUseCase } from '../../../domain/usecases/admin/change-wallet-status.use-case';
import { DismissRiskAlertUseCase } from '../../../domain/usecases/admin/dismiss-risk-alert.use-case';
import { FreezeFromRiskAlertUseCase } from '../../../domain/usecases/admin/freeze-from-risk-alert.use-case';
import { ListAdminTransactionsUseCase } from '../../../domain/usecases/admin/list-admin-transactions.use-case';
import { ListAdminWalletsUseCase } from '../../../domain/usecases/admin/list-admin-wallets.use-case';
import { ListAuditLogsUseCase } from '../../../domain/usecases/admin/list-audit-logs.use-case';
import { ListRiskAlertsUseCase } from '../../../domain/usecases/admin/list-risk-alerts.use-case';
import { ListStatementJobsUseCase } from '../../../domain/usecases/admin/list-statement-jobs.use-case';
import { ListWebhookDeliveriesUseCase } from '../../../domain/usecases/admin/list-webhook-deliveries.use-case';
import { RetryWebhookDeliveryUseCase } from '../../../domain/usecases/admin/retry-webhook-delivery.use-case';
import { ReverseTransferUseCase } from '../../../domain/usecases/admin/reverse-transfer.use-case';
import { RunReconciliationUseCase } from '../../../domain/usecases/admin/run-reconciliation.use-case';
import { RunStatementJobUseCase } from '../../../domain/usecases/admin/run-statement-job.use-case';

/** Adapter of the admin backoffice. The backend authorizes (ROLE_ADMIN) and audits every call. */
// Provided by the lazy admin route (injection.admin.ts), not in root.
@Injectable()
export class AdminFacade {
  private readonly listWalletsUseCase = inject(ListAdminWalletsUseCase);
  private readonly changeWalletStatusUseCase = inject(ChangeWalletStatusUseCase);
  private readonly changeDailyLimitUseCase = inject(ChangeDailyLimitUseCase);
  private readonly reverseTransferUseCase = inject(ReverseTransferUseCase);
  private readonly listStatementJobs = inject(ListStatementJobsUseCase);
  private readonly runStatementJobUseCase = inject(RunStatementJobUseCase);
  private readonly runReconciliationUseCase = inject(RunReconciliationUseCase);
  private readonly listAuditLogsUseCase = inject(ListAuditLogsUseCase);
  private readonly listTransactionsUseCase = inject(ListAdminTransactionsUseCase);
  private readonly listWebhooksUseCase = inject(ListWebhookDeliveriesUseCase);
  private readonly retryWebhookUseCase = inject(RetryWebhookDeliveryUseCase);
  private readonly listRiskAlertsUseCase = inject(ListRiskAlertsUseCase);
  private readonly dismissRiskAlertUseCase = inject(DismissRiskAlertUseCase);
  private readonly freezeFromRiskAlertUseCase = inject(FreezeFromRiskAlertUseCase);

  listWallets(query?: AdminWalletQuery): Observable<PageEntity<AdminWalletEntity>> {
    return this.listWalletsUseCase.execute({ query }).pipe(foldOrThrow());
  }

  changeWalletStatus(
    walletId: string,
    status: WalletStatus,
    reason: string,
  ): Observable<WalletStatusChangeEntity> {
    return this.changeWalletStatusUseCase.execute({ walletId, status, reason }).pipe(foldOrThrow());
  }

  changeDailyLimit(
    walletId: string,
    dailyLimit: number | null,
    reason: string,
  ): Observable<DailyLimitEntity> {
    return this.changeDailyLimitUseCase
      .execute({ walletId, dailyLimit, reason })
      .pipe(foldOrThrow());
  }

  reverseTransfer(
    transferId: string,
    reason: string,
    idempotencyKey: string,
  ): Observable<ReversalResultEntity> {
    return this.reverseTransferUseCase
      .execute({ transferId, reason, idempotencyKey })
      .pipe(foldOrThrow());
  }

  statementJobs(): Observable<readonly StatementJobRunEntity[]> {
    return this.listStatementJobs.execute().pipe(foldOrThrow());
  }

  runStatementJob(month: string): Observable<StatementJobRunEntity> {
    return this.runStatementJobUseCase.execute({ month }).pipe(foldOrThrow());
  }

  runReconciliation(): Observable<ReconciliationReportEntity> {
    return this.runReconciliationUseCase.execute().pipe(foldOrThrow());
  }

  listAuditLogs(query?: AuditLogQuery): Observable<PageEntity<AuditLogEntity>> {
    return this.listAuditLogsUseCase.execute({ query }).pipe(foldOrThrow());
  }

  listTransactions(query?: AdminTransactionQuery): Observable<PageEntity<AdminTransactionEntity>> {
    return this.listTransactionsUseCase.execute({ query }).pipe(foldOrThrow());
  }

  listWebhooks(page?: number, size?: number): Observable<PageEntity<WebhookDeliveryEntity>> {
    return this.listWebhooksUseCase.execute({ page, size }).pipe(foldOrThrow());
  }

  retryWebhook(deliveryId: string): Observable<WebhookDeliveryEntity> {
    return this.retryWebhookUseCase.execute({ deliveryId }).pipe(foldOrThrow());
  }

  listRiskAlerts(query?: RiskAlertQuery): Observable<PageEntity<RiskAlertEntity>> {
    return this.listRiskAlertsUseCase.execute({ query }).pipe(foldOrThrow());
  }

  dismissRiskAlert(alertId: string): Observable<RiskAlertEntity> {
    return this.dismissRiskAlertUseCase.execute({ alertId }).pipe(foldOrThrow());
  }

  freezeFromRiskAlert(alertId: string): Observable<RiskAlertEntity> {
    return this.freezeFromRiskAlertUseCase.execute({ alertId }).pipe(foldOrThrow());
  }
}
