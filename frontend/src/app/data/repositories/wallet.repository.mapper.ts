import {
  DailyLimit,
  DailySummaryResponse,
  TopupResponse,
  TransactionFeed,
  TransactionItem,
  TransactionPage,
  WalletSummary,
} from '../../core/models/wallet.models';
import {
  TransactionEntity,
  TransactionFeedEntity,
} from '../../domain/entities/wallet/transaction.entity';
import {
  DailyLimitEntity,
  DailySummaryEntity,
  TopupResultEntity,
  WalletEntity,
} from '../../domain/entities/wallet/wallet.entity';
import { PageEntity } from '../../domain/shared/page.entity';
import { toPageEntity } from './page.mapper';

/**
 * DTO -> entity for the wallet area (AIS `*Entity.fromJson(responseModel.toJson())`, kept out of the entity
 * here). Fields are copied one by one, so a renamed or missing backend field fails the type check here
 * instead of leaking into the screens.
 */
export function toTransactionEntity(dto: TransactionItem): TransactionEntity {
  return {
    id: dto.id,
    entryType: dto.entryType,
    direction: dto.direction,
    amount: dto.amount,
    balanceAfter: dto.balanceAfter,
    counterpartyEmail: dto.counterpartyEmail,
    referenceId: dto.referenceId,
    note: dto.note,
    createdAt: dto.createdAt,
  };
}

export function toTransactionFeedEntity(dto: TransactionFeed): TransactionFeedEntity {
  return {
    items: dto.items.map(toTransactionEntity),
    nextCursor: dto.nextCursor,
    hasMore: dto.hasMore,
  };
}

export function toWalletEntity(dto: WalletSummary): WalletEntity {
  return {
    walletId: dto.walletId,
    email: dto.email,
    fullName: dto.fullName,
    balance: dto.balance,
    currency: dto.currency,
    status: dto.status,
    updatedAt: dto.updatedAt,
  };
}

export function toTopupResultEntity(dto: TopupResponse): TopupResultEntity {
  return {
    topupId: dto.topupId,
    walletId: dto.walletId,
    amount: dto.amount,
    balanceAfter: dto.balanceAfter,
    status: dto.status,
    createdAt: dto.createdAt,
  };
}

export function toDailyLimitEntity(dto: DailyLimit): DailyLimitEntity {
  return {
    dailyLimit: dto.dailyLimit,
    customLimit: dto.customLimit,
    usedToday: dto.usedToday,
    remainingToday: dto.remainingToday,
    resetsAt: dto.resetsAt,
  };
}

export function toDailySummaryEntity(dto: DailySummaryResponse): DailySummaryEntity {
  return {
    days: dto.days,
    items: dto.items.map((item) => ({
      date: item.date,
      totalIn: item.totalIn,
      totalOut: item.totalOut,
      transferCount: item.transferCount,
    })),
  };
}

export function toTransactionPageEntity(dto: TransactionPage): PageEntity<TransactionEntity> {
  return toPageEntity(dto, toTransactionEntity);
}
