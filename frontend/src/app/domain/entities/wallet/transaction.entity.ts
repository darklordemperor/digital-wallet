/** Kind of ledger entry. */
export type TransactionType =
  | 'TOPUP'
  | 'TRANSFER_IN'
  | 'TRANSFER_OUT'
  | 'REVERSAL_IN'
  | 'REVERSAL_OUT'
  | 'BANK_OUT'
  | 'BANK_REFUND';

/** One ledger entry of the signed-in user's wallet (newest first in every list). */
export interface TransactionEntity {
  readonly id: string;
  readonly entryType: TransactionType;
  readonly direction: 'CREDIT' | 'DEBIT';
  /** THB, always positive; `direction` says whether it came in or went out. */
  readonly amount: number;
  readonly balanceAfter: number;
  readonly counterpartyEmail: string | null;
  /** Transfer / top-up / reversal id the entry belongs to (opens its receipt). */
  readonly referenceId: string;
  readonly note: string | null;
  /** ISO-8601 instant. */
  readonly createdAt: string;
}

/** A keyset ("load more") page: stable while new transactions arrive. */
export interface TransactionFeedEntity {
  readonly items: readonly TransactionEntity[];
  /** Pass back to get the next, older page; null on the last page. */
  readonly nextCursor: string | null;
  readonly hasMore: boolean;
}

/** Filters shared by the history list, the CSV export and the feed. Dates are ISO-8601 instants. */
export interface TransactionFilter {
  readonly type?: TransactionType | '';
  readonly from?: string;
  readonly to?: string;
}
