import { Provider } from '@angular/core';
import { AdminRepositoryImpl } from './data/repositories/admin.repository.impl';
import { AdminRepository } from './domain/repositories/admin.repository';
import { ChangeDailyLimitUseCase } from './domain/usecases/admin/change-daily-limit.use-case';
import { ChangeWalletStatusUseCase } from './domain/usecases/admin/change-wallet-status.use-case';
import { DismissRiskAlertUseCase } from './domain/usecases/admin/dismiss-risk-alert.use-case';
import { FreezeFromRiskAlertUseCase } from './domain/usecases/admin/freeze-from-risk-alert.use-case';
import { ListAdminTransactionsUseCase } from './domain/usecases/admin/list-admin-transactions.use-case';
import { ListAdminWalletsUseCase } from './domain/usecases/admin/list-admin-wallets.use-case';
import { ListAuditLogsUseCase } from './domain/usecases/admin/list-audit-logs.use-case';
import { ListRiskAlertsUseCase } from './domain/usecases/admin/list-risk-alerts.use-case';
import { ListStatementJobsUseCase } from './domain/usecases/admin/list-statement-jobs.use-case';
import { ListWebhookDeliveriesUseCase } from './domain/usecases/admin/list-webhook-deliveries.use-case';
import { RetryWebhookDeliveryUseCase } from './domain/usecases/admin/retry-webhook-delivery.use-case';
import { ReverseTransferUseCase } from './domain/usecases/admin/reverse-transfer.use-case';
import { RunReconciliationUseCase } from './domain/usecases/admin/run-reconciliation.use-case';
import { RunStatementJobUseCase } from './domain/usecases/admin/run-statement-job.use-case';
import { AdminFacade } from './features/admin/data-access/admin.facade';
import { useCase } from './injection';

/**
 * Admin area of the composition root (see injection.ts). Provided by the lazy `/admin` route
 * (admin.routes.ts), so the admin repository, use cases and adapter load only for administrators.
 */
export function provideAdminDomain(): Provider[] {
  return [
    { provide: AdminRepository, useClass: AdminRepositoryImpl },
    useCase(ChangeDailyLimitUseCase, AdminRepository),
    useCase(ChangeWalletStatusUseCase, AdminRepository),
    useCase(DismissRiskAlertUseCase, AdminRepository),
    useCase(FreezeFromRiskAlertUseCase, AdminRepository),
    useCase(ListAdminTransactionsUseCase, AdminRepository),
    useCase(ListAdminWalletsUseCase, AdminRepository),
    useCase(ListAuditLogsUseCase, AdminRepository),
    useCase(ListRiskAlertsUseCase, AdminRepository),
    useCase(ListStatementJobsUseCase, AdminRepository),
    useCase(ListWebhookDeliveriesUseCase, AdminRepository),
    useCase(RetryWebhookDeliveryUseCase, AdminRepository),
    useCase(ReverseTransferUseCase, AdminRepository),
    useCase(RunReconciliationUseCase, AdminRepository),
    useCase(RunStatementJobUseCase, AdminRepository),
    AdminFacade,
  ];
}
