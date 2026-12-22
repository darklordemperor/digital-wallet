import { Observable } from 'rxjs';
import { Either } from '../shared/either';
import { FailureEntity } from '../shared/failure.entity';
import { PageEntity } from '../shared/page.entity';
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
} from '../entities/admin/admin.entity';
import { DailyLimitEntity, WalletStatus } from '../entities/wallet/wallet.entity';

/** Admin backoffice; the backend authorizes (ROLE_ADMIN) and audits every call. Bound to `AdminRepositoryImpl`. */
export abstract class AdminRepository {
  abstract listWallets(
    query?: AdminWalletQuery,
  ): Observable<Either<FailureEntity, PageEntity<AdminWalletEntity>>>;

  abstract changeWalletStatus(
    walletId: string,
    status: WalletStatus,
    reason: string,
  ): Observable<Either<FailureEntity, WalletStatusChangeEntity>>;

  abstract changeDailyLimit(
    walletId: string,
    dailyLimit: number | null,
    reason: string,
  ): Observable<Either<FailureEntity, DailyLimitEntity>>;

  abstract reverseTransfer(
    transferId: string,
    reason: string,
    idempotencyKey: string,
  ): Observable<Either<FailureEntity, ReversalResultEntity>>;

  abstract statementJobs(): Observable<Either<FailureEntity, readonly StatementJobRunEntity[]>>;

  abstract runStatementJob(month: string): Observable<Either<FailureEntity, StatementJobRunEntity>>;

  abstract runReconciliation(): Observable<Either<FailureEntity, ReconciliationReportEntity>>;

  abstract listAuditLogs(
    query?: AuditLogQuery,
  ): Observable<Either<FailureEntity, PageEntity<AuditLogEntity>>>;

  abstract listTransactions(
    query?: AdminTransactionQuery,
  ): Observable<Either<FailureEntity, PageEntity<AdminTransactionEntity>>>;

  abstract listWebhooks(
    page?: number,
    size?: number,
  ): Observable<Either<FailureEntity, PageEntity<WebhookDeliveryEntity>>>;

  abstract retryWebhook(
    deliveryId: string,
  ): Observable<Either<FailureEntity, WebhookDeliveryEntity>>;

  abstract listRiskAlerts(
    query?: RiskAlertQuery,
  ): Observable<Either<FailureEntity, PageEntity<RiskAlertEntity>>>;

  abstract dismissRiskAlert(alertId: string): Observable<Either<FailureEntity, RiskAlertEntity>>;

  abstract freezeFromRiskAlert(alertId: string): Observable<Either<FailureEntity, RiskAlertEntity>>;
}
