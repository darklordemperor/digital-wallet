import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Either } from '../../domain/shared/either';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { AdminApiService } from '../../core/api/admin-api.service';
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
} from '../../domain/entities/admin/admin.entity';
import { DailyLimitEntity, WalletStatus } from '../../domain/entities/wallet/wallet.entity';
import { AdminRepository } from '../../domain/repositories/admin.repository';
import { PageEntity } from '../../domain/shared/page.entity';
import {
  toAdminTransactionEntity,
  toAdminWalletEntity,
  toAuditLogEntity,
  toReconciliationReportEntity,
  toRiskAlertEntity,
  toStatementJobRunEntity,
  toWalletStatusChangeEntity,
  toWebhookDeliveryEntity,
} from './admin.repository.mapper';
import { toPageEntity } from './page.mapper';
import { toEither, withoutTrailingUndefined } from './to-either';
import { toDailyLimitEntity } from './wallet.repository.mapper';

/** `AdminRepository` over the REST API. */
@Injectable()
export class AdminRepositoryImpl extends AdminRepository {
  private readonly api = inject(AdminApiService);

  listWallets(
    query?: AdminWalletQuery,
  ): Observable<Either<FailureEntity, PageEntity<AdminWalletEntity>>> {
    return this.api
      .listWallets(...withoutTrailingUndefined(query))
      .pipe(toEither((page) => toPageEntity(page, toAdminWalletEntity)));
  }

  changeWalletStatus(
    walletId: string,
    status: WalletStatus,
    reason: string,
  ): Observable<Either<FailureEntity, WalletStatusChangeEntity>> {
    return this.api
      .changeWalletStatus(walletId, status, reason)
      .pipe(toEither(toWalletStatusChangeEntity));
  }

  changeDailyLimit(
    walletId: string,
    dailyLimit: number | null,
    reason: string,
  ): Observable<Either<FailureEntity, DailyLimitEntity>> {
    return this.api
      .changeDailyLimit(walletId, dailyLimit, reason)
      .pipe(toEither(toDailyLimitEntity));
  }

  reverseTransfer(
    transferId: string,
    reason: string,
    idempotencyKey: string,
  ): Observable<Either<FailureEntity, ReversalResultEntity>> {
    return this.api.reverseTransfer(transferId, reason, idempotencyKey).pipe(
      toEither((res) => ({
        reversalId: res.reversalId,
        transferId: res.transferId,
        amount: res.amount,
      })),
    );
  }

  statementJobs(): Observable<Either<FailureEntity, readonly StatementJobRunEntity[]>> {
    return this.api.statementJobs().pipe(toEither((list) => list.map(toStatementJobRunEntity)));
  }

  runStatementJob(month: string): Observable<Either<FailureEntity, StatementJobRunEntity>> {
    return this.api.runStatementJob(month).pipe(toEither(toStatementJobRunEntity));
  }

  runReconciliation(): Observable<Either<FailureEntity, ReconciliationReportEntity>> {
    return this.api.runReconciliation().pipe(toEither(toReconciliationReportEntity));
  }

  listAuditLogs(
    query?: AuditLogQuery,
  ): Observable<Either<FailureEntity, PageEntity<AuditLogEntity>>> {
    return this.api
      .listAuditLogs(...withoutTrailingUndefined(query))
      .pipe(toEither((page) => toPageEntity(page, toAuditLogEntity)));
  }

  listTransactions(
    query?: AdminTransactionQuery,
  ): Observable<Either<FailureEntity, PageEntity<AdminTransactionEntity>>> {
    return this.api
      .listTransactions(...withoutTrailingUndefined(query))
      .pipe(toEither((page) => toPageEntity(page, toAdminTransactionEntity)));
  }

  listWebhooks(
    page?: number,
    size?: number,
  ): Observable<Either<FailureEntity, PageEntity<WebhookDeliveryEntity>>> {
    return this.api
      .listWebhooks(...withoutTrailingUndefined(page, size))
      .pipe(toEither((res) => toPageEntity(res, toWebhookDeliveryEntity)));
  }

  retryWebhook(deliveryId: string): Observable<Either<FailureEntity, WebhookDeliveryEntity>> {
    return this.api.retryWebhook(deliveryId).pipe(toEither(toWebhookDeliveryEntity));
  }

  listRiskAlerts(
    query?: RiskAlertQuery,
  ): Observable<Either<FailureEntity, PageEntity<RiskAlertEntity>>> {
    return this.api
      .listRiskAlerts(...withoutTrailingUndefined(query))
      .pipe(toEither((page) => toPageEntity(page, toRiskAlertEntity)));
  }

  dismissRiskAlert(alertId: string): Observable<Either<FailureEntity, RiskAlertEntity>> {
    return this.api.dismissRiskAlert(alertId).pipe(toEither(toRiskAlertEntity));
  }

  freezeFromRiskAlert(alertId: string): Observable<Either<FailureEntity, RiskAlertEntity>> {
    return this.api.freezeFromRiskAlert(alertId).pipe(toEither(toRiskAlertEntity));
  }
}
