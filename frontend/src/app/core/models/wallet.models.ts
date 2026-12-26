import type { ApiErrorCode } from '../errors/error-messages';

export interface UserSummary {
  id: string;
  email: string;
  fullName: string;
  /** Missing in sessions stored before the role was added; treat as USER. */
  role?: UserRole;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserSummary;
  walletId: string;
}

/** Returned by /auth/login instead of a session when the account has 2FA on. */
export interface MfaChallenge {
  mfaRequired: true;
  challengeToken: string;
  expiresIn: number;
}

export type LoginResponse = AuthResponse | MfaChallenge;

export function isMfaChallenge(res: LoginResponse): res is MfaChallenge {
  return (res as MfaChallenge).mfaRequired === true;
}

/** One sign-in on one device. */
export interface SignedInDevice {
  id: string;
  userAgent: string | null;
  startedAt: string;
  lastActiveAt: string;
  current: boolean;
}

/** `backedUp`: synchronized between the devices of the user. */
export interface PasskeyInfo {
  id: string;
  name: string;
  backedUp: boolean;
  createdAt: string;
  lastUsedAt: string | null;
}

export interface MfaStatus {
  enabled: boolean;
  recoveryCodesRemaining: number;
}

export interface MfaSetup {
  secret: string;
  otpauthUri: string;
}

export interface RefreshResponse {
  accessToken: string;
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
  /** Only set when the transfer was addressed by email. */
  recipientEmail: string | null;
  recipientName: string;
  /** Masked alias the sender used, e.g. "KBANK xxx-x-x4567-x"; null for email. */
  recipientDisplay: string | null;
  amount: number;
  balanceAfter: number;
  note: string | null;
  status: string;
  createdAt: string;
}

export type TransactionEntryType =
  | 'TOPUP'
  | 'TRANSFER_IN'
  | 'TRANSFER_OUT'
  | 'REVERSAL_IN'
  | 'REVERSAL_OUT'
  | 'BANK_OUT'
  | 'BANK_REFUND';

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

/** Keyset page from GET /api/v1/transactions/feed; pass nextCursor back to get older rows. */
export interface TransactionFeed {
  items: TransactionItem[];
  nextCursor: string | null;
  hasMore: boolean;
}

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  /** Generated union of every backend error code (compile-time checked comparisons). */
  code?: ApiErrorCode;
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

/** Pushed over SSE when money arrives. Carries no emails. */
export interface LiveNotification {
  id: string;
  type: string;
  title: string;
  body: string;
  amount: number;
  currency: string;
  createdAt: string;
}

export interface AppNotification {
  id: string;
  type: string;
  title: string;
  body: string;
  referenceId: string | null;
  read: boolean;
  createdAt: string;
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
  dailyTransferLimit: number | null;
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

export type ScheduleFrequency = 'ONCE' | 'DAILY' | 'WEEKLY' | 'MONTHLY';
export type ScheduleStatus = 'ACTIVE' | 'PAUSED' | 'CANCELLED' | 'COMPLETED' | 'FAILED';

export interface ScheduledTransfer {
  id: string;
  recipientEmail: string | null;
  recipientType: RecipientType;
  recipientBankCode: string | null;
  recipientDisplay: string;
  amount: number;
  note: string | null;
  frequency: ScheduleFrequency;
  startAt: string;
  nextRunAt: string | null;
  status: ScheduleStatus;
  runCount: number;
  lastRunAt: string | null;
  lastErrorCode: string | null;
  createdAt: string;
}

export interface CreateScheduledTransferRequest {
  recipient: RecipientInput;
  amount: number;
  note: string | null;
  frequency: ScheduleFrequency;
  startAt: string;
  /** Needed for large amounts when 2FA is on. */
  otp?: string;
}

export interface DailyLimit {
  dailyLimit: number;
  customLimit: boolean;
  usedToday: number;
  remainingToday: number;
  resetsAt: string;
}

export interface ReconciliationReport {
  checkedAt: string;
  walletsChecked: number;
  mismatchCount: number;
  mismatches: { walletId: string; walletBalance: number; ledgerBalance: number }[];
  /** System-wide double-entry checks (optional so older backends still parse). */
  invariants?: { name: string; description: string; violations: number }[];
  totalWalletBalance?: number;
  totalTopups?: number;
  totalSentOut?: number;
}

export type RecipientType = 'EMAIL' | 'PROMPTPAY_PHONE' | 'BANK_ACCOUNT';
export type AliasType = Exclude<RecipientType, 'EMAIL'>;

export interface Bank {
  code: string;
  shortName: string;
  nameTh: string;
  nameEn: string;
  color: string;
  accountLengths: number[];
}

/** A recipient address as sent to the API. bankCode only for BANK_ACCOUNT. */
export interface RecipientInput {
  type: AliasType;
  bankCode?: string | null;
  value: string;
}

export interface RecipientPreview {
  type: AliasType;
  bankCode: string | null;
  maskedValue: string;
  maskedName: string;
  avatarUrl?: string | null;
}

export interface SavedRecipient {
  id: string;
  nickname: string;
  type: AliasType;
  bankCode: string | null;
  value: string;
  display: string;
  createdAt: string;
}

export interface PaymentAlias {
  id: string;
  type: AliasType;
  bankCode: string | null;
  value: string;
  display: string;
  createdAt: string;
}

export interface TransferOtpRequest {
  /** EMAIL: code sent to the mock mailbox; TOTP: use the authenticator app; NONE: no code needed. */
  method: 'EMAIL' | 'TOTP' | 'NONE';
  challengeId: string | null;
  maskedEmail: string | null;
  reference: string | null;
  expiresIn: number;
}

export interface BankTransfer {
  id: string;
  accountDisplay: string;
  amount: number;
  note: string | null;
  status: 'PENDING' | 'COMPLETED' | 'REFUNDED';
  failureReason: string | null;
  createdAt: string;
  finishedAt: string | null;
}

export interface CreateBankTransfer {
  accountNumber: string;
  amount: number;
  note: string | null;
  otp?: string;
  otpChallengeId?: string | null;
}

export interface MockEmail {
  id: string;
  to: string;
  subject: string;
  body: string;
  sentAt: string;
}

export interface TransferReceipt {
  transferId: string;
  reference: string;
  status: 'COMPLETED' | 'REVERSED';
  viewerRole: 'SENDER' | 'RECIPIENT';
  amount: number;
  fee: number;
  note: string | null;
  createdAt: string;
  senderName: string;
  recipientName: string;
  recipientDisplay: string;
  recipientType: RecipientType;
  recipientBankCode: string | null;
  balanceAfter: number | null;
}

export interface FavoriteTransfer {
  id: string;
  nickname: string;
  recipientType: RecipientType;
  bankCode: string | null;
  recipientValue: string;
  recipientDisplay: string;
  recipientName: string;
  amount: number;
  note: string | null;
  createdAt: string;
}

export interface UserProfile {
  userId: string;
  email: string;
  firstName: string;
  lastName: string | null;
  nickname: string | null;
  fullName: string;
  avatarUrl: string | null;
  emailVerified: boolean;
}

export interface SavedCard {
  id: string;
  userId: string;
  cardToken: string;
  brand: string;
  last4: string;
  expMonth: number;
  expYear: number;
  holderName: string;
  nickname: string | null;
  createdAt: string;
}

export interface CardTopupIntentView {
  intentId: string;
  status: 'PENDING_3DS' | 'SUCCEEDED' | 'FAILED' | 'EXPIRED';
  amount: number;
  cardBrand: string;
  cardLast4: string;
  expMonth: number;
  expYear: number;
  holderName: string;
  otpReference: string;
  maskedEmail: string;
  expiresAt: string;
  providerEventId: string | null;
  failureReason: string | null;
  topupId: string | null;
  balanceAfter: number | null;
}

export interface AdminTransaction {
  entryId: string;
  referenceId: string;
  entryType: TransactionEntryType;
  direction: 'CREDIT' | 'DEBIT';
  userEmail: string;
  counterpartyEmail: string | null;
  amount: number;
  balanceAfter: number;
  note: string | null;
  transferStatus: string | null;
  createdAt: string;
}

export interface WebhookDelivery {
  id: string;
  intentId: string | null;
  eventId: string;
  eventType: string;
  httpStatus: number;
  deliveryStatus: 'DELIVERED' | 'FAILED' | string;
  attemptCount: number;
  errorMessage: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface RiskAlert {
  id: string;
  userId: string;
  userEmail: string;
  walletId: string;
  transferId: string | null;
  ruleCode: 'HIGH_AMOUNT_RATIO' | 'VELOCITY_BURST' | string;
  severity: 'HIGH' | 'MEDIUM' | 'LOW' | string;
  summary: string;
  status: 'OPEN' | 'DISMISSED' | 'ACTIONED' | string;
  resolvedBy: string | null;
  resolvedAt: string | null;
  createdAt: string;
}

/** One run of the monthly statement Spring Batch job (latest execution per month). */
export interface StatementJobRun {
  executionId: number;
  month: string;
  status: string;
  startTime: string | null;
  endTime: string | null;
  statementsWritten: number;
  exitDescription: string | null;
}
