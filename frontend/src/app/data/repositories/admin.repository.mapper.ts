import {
  AdminTransaction,
  AdminWallet,
  AuditLogEntry,
  ReconciliationReport,
  RiskAlert,
  StatementJobRun,
  WalletStatusResponse,
  WebhookDelivery,
} from '../../core/models/wallet.models';
import {
  AdminTransactionEntity,
  AdminWalletEntity,
  AuditLogEntity,
  ReconciliationReportEntity,
  RiskAlertEntity,
  StatementJobRunEntity,
  WalletStatusChangeEntity,
  WebhookDeliveryEntity,
} from '../../domain/entities/admin/admin.entity';

export function toAdminWalletEntity(dto: AdminWallet): AdminWalletEntity {
  return {
    walletId: dto.walletId,
    userId: dto.userId,
    email: dto.email,
    fullName: dto.fullName,
    role: dto.role,
    balance: dto.balance,
    currency: dto.currency,
    status: dto.status,
    dailyTransferLimit: dto.dailyTransferLimit,
    updatedAt: dto.updatedAt,
  };
}

export function toWalletStatusChangeEntity(dto: WalletStatusResponse): WalletStatusChangeEntity {
  return { walletId: dto.walletId, status: dto.status, updatedAt: dto.updatedAt };
}

export function toAuditLogEntity(dto: AuditLogEntry): AuditLogEntity {
  return {
    id: dto.id,
    actorUserId: dto.actorUserId,
    actorEmail: dto.actorEmail,
    action: dto.action,
    entityType: dto.entityType,
    entityId: dto.entityId,
    requestId: dto.requestId,
    metadata: dto.metadata,
    createdAt: dto.createdAt,
  };
}

export function toReconciliationReportEntity(
  dto: ReconciliationReport,
): ReconciliationReportEntity {
  return {
    checkedAt: dto.checkedAt,
    walletsChecked: dto.walletsChecked,
    mismatchCount: dto.mismatchCount,
    mismatches: dto.mismatches.map((m) => ({
      walletId: m.walletId,
      walletBalance: m.walletBalance,
      ledgerBalance: m.ledgerBalance,
    })),
    invariants: dto.invariants?.map((i) => ({
      name: i.name,
      description: i.description,
      violations: i.violations,
    })),
    totalWalletBalance: dto.totalWalletBalance,
    totalTopups: dto.totalTopups,
    totalSentOut: dto.totalSentOut,
  };
}

export function toAdminTransactionEntity(dto: AdminTransaction): AdminTransactionEntity {
  return {
    entryId: dto.entryId,
    referenceId: dto.referenceId,
    entryType: dto.entryType,
    direction: dto.direction,
    userEmail: dto.userEmail,
    counterpartyEmail: dto.counterpartyEmail,
    amount: dto.amount,
    balanceAfter: dto.balanceAfter,
    note: dto.note,
    transferStatus: dto.transferStatus,
    createdAt: dto.createdAt,
  };
}

export function toWebhookDeliveryEntity(dto: WebhookDelivery): WebhookDeliveryEntity {
  return {
    id: dto.id,
    intentId: dto.intentId,
    eventId: dto.eventId,
    eventType: dto.eventType,
    httpStatus: dto.httpStatus,
    deliveryStatus: dto.deliveryStatus,
    attemptCount: dto.attemptCount,
    errorMessage: dto.errorMessage,
    createdAt: dto.createdAt,
    updatedAt: dto.updatedAt,
  };
}

export function toRiskAlertEntity(dto: RiskAlert): RiskAlertEntity {
  return {
    id: dto.id,
    userId: dto.userId,
    userEmail: dto.userEmail,
    walletId: dto.walletId,
    transferId: dto.transferId,
    ruleCode: dto.ruleCode,
    severity: dto.severity,
    summary: dto.summary,
    status: dto.status,
    resolvedBy: dto.resolvedBy,
    resolvedAt: dto.resolvedAt,
    createdAt: dto.createdAt,
  };
}

export function toStatementJobRunEntity(dto: StatementJobRun): StatementJobRunEntity {
  return {
    executionId: dto.executionId,
    month: dto.month,
    status: dto.status,
    startTime: dto.startTime,
    endTime: dto.endTime,
    statementsWritten: dto.statementsWritten,
    exitDescription: dto.exitDescription,
  };
}
