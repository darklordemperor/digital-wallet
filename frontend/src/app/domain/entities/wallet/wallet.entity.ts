export type WalletStatus = 'ACTIVE' | 'FROZEN';

/** The signed-in user's wallet. The balance always comes from the server, never computed here. */
export interface WalletEntity {
  readonly walletId: string;
  readonly email: string;
  readonly fullName: string;
  readonly balance: number;
  readonly currency: string;
  readonly status: WalletStatus;
  readonly updatedAt: string;
}

export interface TopupResultEntity {
  readonly topupId: string;
  readonly walletId: string;
  readonly amount: number;
  readonly balanceAfter: number;
  readonly status: string;
  readonly createdAt: string;
}

/** Today's transfer allowance (Asia/Bangkok business day). */
export interface DailyLimitEntity {
  readonly dailyLimit: number;
  /** True when an admin set a limit for this wallet; false = the default limit. */
  readonly customLimit: boolean;
  readonly usedToday: number;
  readonly remainingToday: number;
  readonly resetsAt: string;
}

export interface DailySummaryItemEntity {
  readonly date: string;
  readonly totalIn: number;
  readonly totalOut: number;
  readonly transferCount: number;
}

/** Money in / out per day for the dashboard chart. */
export interface DailySummaryEntity {
  readonly days: number;
  readonly items: readonly DailySummaryItemEntity[];
}
