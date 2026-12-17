export interface UserSummary {
  id: string;
  email: string;
  fullName: string;
  /** Missing in sessions stored before the role was added; treat as USER. */
  role?: UserRole;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserSummary;
  walletId: string;
}

export interface RefreshResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
}

export interface WalletSummary {
  walletId: string;
  email: string;
  fullName: string;
  balance: number;
  currency: string;
  status: 'ACTIVE' | 'FROZEN';
  updatedAt: string;
}

export interface TopupResponse {
  topupId: string;
  walletId: string;
  amount: number;
  balanceAfter: number;
  status: string;
  createdAt: string;
}

export interface TransferResponse {
  transferId: string;
  fromWalletId: string;
  toWalletId: string;
  recipientEmail: string;
  amount: number;
  balanceAfter: number;
  note: string | null;
  status: string;
  createdAt: string;
}

export type TransactionEntryType = 'TOPUP' | 'TRANSFER_IN' | 'TRANSFER_OUT';

export interface TransactionItem {
  id: string;
  entryType: TransactionEntryType;
  direction: 'CREDIT' | 'DEBIT';
  amount: number;
  balanceAfter: number;
  counterpartyEmail: string | null;
  referenceId: string;
  note: string | null;
  createdAt: string;
}

export interface TransactionPage {
  items: TransactionItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  code?: string;
  requestId?: string;
  errors?: Record<string, string>;
}

export interface DailySummaryItem {
  date: string;
  totalIn: number;
  totalOut: number;
  transferCount: number;
}

export interface DailySummaryResponse {
  days: number;
  items: DailySummaryItem[];
}

export interface TransferNotificationEvent {
  transferId: string;
  senderEmail: string;
  recipientEmail: string;
  amount: number;
  currency: string;
  occurredAt: string;
}

export type UserRole = 'USER' | 'ADMIN';
export type WalletStatus = 'ACTIVE' | 'FROZEN';

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AdminWallet {
  walletId: string;
  userId: string;
  email: string;
  fullName: string;
  role: UserRole;
  balance: number;
  currency: string;
  status: WalletStatus;
  updatedAt: string;
}

export interface WalletStatusResponse {
  walletId: string;
  status: WalletStatus;
  updatedAt: string;
}

export interface AuditLogEntry {
  id: string;
  actorUserId: string | null;
  actorEmail: string | null;
  action: string;
  entityType: string;
  entityId: string;
  requestId: string | null;
  metadata: Record<string, unknown>;
  createdAt: string;
}
