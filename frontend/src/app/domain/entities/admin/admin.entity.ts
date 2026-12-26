import { TransactionType } from '../wallet/transaction.entity';
import { WalletStatus } from '../wallet/wallet.entity';

export type UserRole = 'USER' | 'ADMIN';

export interface AdminWalletEntity {
  readonly walletId: string;
  readonly userId: string;
  readonly email: string;
  readonly fullName: string;
  readonly role: UserRole;
  readonly balance: number;
  readonly currency: string;
  readonly status: WalletStatus;
  /** Null = the default limit applies. */
  readonly dailyTransferLimit: number | null;
  readonly updatedAt: string;
}

export interface WalletStatusChangeEntity {
  readonly walletId: string;
  readonly status: WalletStatus;
  readonly updatedAt: string;
}

export interface AuditLogEntity {
  readonly id: string;
  readonly actorUserId: string | null;
  readonly actorEmail: string | null;
  readonly action: string;
  readonly entityType: string;
  readonly entityId: string;
  readonly requestId: string | null;
  readonly metadata: Readonly<Record<string, unknown>>;
  readonly createdAt: string;
}

export interface ReconciliationReportEntity {
  readonly checkedAt: string;
  readonly walletsChecked: number;
  readonly mismatchCount: number;
  readonly mismatches: readonly {
    readonly walletId: string;
    readonly walletBalance: number;
    readonly ledgerBalance: number;
  }[];
  /** System-wide double-entry checks (optional so older backends still parse). */
  readonly invariants?: readonly {
    readonly name: string;
    readonly description: string;
    readonly violations: number;
  }[];
  readonly totalWalletBalance?: number;
  readonly totalTopups?: number;
  /** Left for another bank and did not come back. */
  readonly totalSentOut?: number;
}

/** A ledger entry of any customer, for the admin monitor. */
export interface AdminTransactionEntity {
  readonly entryId: string;
  readonly referenceId: string;
  readonly entryType: TransactionType;
  readonly direction: 'CREDIT' | 'DEBIT';
  readonly userEmail: string;
  readonly counterpartyEmail: string | null;
  readonly amount: number;
  readonly balanceAfter: number;
  readonly note: string | null;
  readonly transferStatus: string | null;
  readonly createdAt: string;
}

export interface WebhookDeliveryEntity {
  readonly id: string;
  readonly intentId: string | null;
  readonly eventId: string;
  readonly eventType: string;
  readonly httpStatus: number;
  readonly deliveryStatus: 'DELIVERED' | 'FAILED' | string;
  readonly attemptCount: number;
  readonly errorMessage: string | null;
  readonly createdAt: string;
  readonly updatedAt: string;
}

export interface RiskAlertEntity {
  readonly id: string;
  readonly userId: string;
  readonly userEmail: string;
  readonly walletId: string;
  readonly transferId: string | null;
  readonly ruleCode: 'HIGH_AMOUNT_RATIO' | 'VELOCITY_BURST' | string;
  readonly severity: 'HIGH' | 'MEDIUM' | 'LOW' | string;
  readonly summary: string;
  readonly status: 'OPEN' | 'DISMISSED' | 'ACTIONED' | string;
  readonly resolvedBy: string | null;
  readonly resolvedAt: string | null;
  readonly createdAt: string;
}

/** One run of the monthly statement batch job (latest execution per month). */
export interface StatementJobRunEntity {
  readonly executionId: number;
  readonly month: string;
  readonly status: string;
  readonly startTime: string | null;
  readonly endTime: string | null;
  readonly statementsWritten: number;
  readonly exitDescription: string | null;
}

export interface ReversalResultEntity {
  readonly reversalId: string;
  readonly transferId: string;
  readonly amount: number;
}

export interface AdminWalletQuery {
  readonly email?: string;
  readonly status?: WalletStatus | '';
  readonly page?: number;
  readonly size?: number;
}

export interface AuditLogQuery {
  readonly action?: string;
  readonly entityId?: string;
  readonly page?: number;
  readonly size?: number;
}

export interface AdminTransactionQuery {
  readonly email?: string;
  readonly type?: string;
  readonly page?: number;
  readonly size?: number;
}

export interface RiskAlertQuery {
  readonly status?: string;
  readonly page?: number;
  readonly size?: number;
}
