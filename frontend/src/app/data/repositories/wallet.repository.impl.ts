import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Either } from '../../domain/shared/either';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { WalletApiService } from '../../core/api/wallet-api.service';
import {
  TransactionEntity,
  TransactionFeedEntity,
  TransactionFilter,
} from '../../domain/entities/wallet/transaction.entity';
import {
  DailyLimitEntity,
  DailySummaryEntity,
  TopupResultEntity,
  WalletEntity,
} from '../../domain/entities/wallet/wallet.entity';
import { WalletRepository } from '../../domain/repositories/wallet.repository';
import { PageEntity } from '../../domain/shared/page.entity';
import { toEither, withoutTrailingUndefined } from './to-either';
import {
  toDailyLimitEntity,
  toDailySummaryEntity,
  toTopupResultEntity,
  toTransactionFeedEntity,
  toTransactionPageEntity,
  toWalletEntity,
} from './wallet.repository.mapper';

/** `WalletRepository` over the REST API (AIS `PaymentBillingRepositoryImpl`). */
@Injectable()
export class WalletRepositoryImpl extends WalletRepository {
  private readonly api = inject(WalletApiService);

  getMyWallet(): Observable<Either<FailureEntity, WalletEntity>> {
    return this.api.getMyWallet().pipe(toEither(toWalletEntity));
  }

  getDailyLimit(): Observable<Either<FailureEntity, DailyLimitEntity>> {
    return this.api.getDailyLimit().pipe(toEither(toDailyLimitEntity));
  }

  topup(
    amount: number,
    idempotencyKey: string,
  ): Observable<Either<FailureEntity, TopupResultEntity>> {
    return this.api.topup(amount, idempotencyKey).pipe(toEither(toTopupResultEntity));
  }

  getDailySummary(days?: number): Observable<Either<FailureEntity, DailySummaryEntity>> {
    return this.api
      .getDailySummary(...withoutTrailingUndefined(days))
      .pipe(toEither(toDailySummaryEntity));
  }

  getTransactions(
    query?: TransactionFilter & { page?: number; size?: number },
  ): Observable<Either<FailureEntity, PageEntity<TransactionEntity>>> {
    return this.api
      .getTransactions(...withoutTrailingUndefined(query))
      .pipe(toEither(toTransactionPageEntity));
  }

  getTransactionFeed(
    filter: TransactionFilter,
    page: { cursor: string | null; limit: number },
  ): Observable<Either<FailureEntity, TransactionFeedEntity>> {
    return this.api
      .getTransactionFeed({ ...filter, cursor: page.cursor, limit: page.limit })
      .pipe(toEither(toTransactionFeedEntity));
  }

  exportTransactionsCsv(filter: TransactionFilter): Observable<Either<FailureEntity, Blob>> {
    return this.api.exportTransactionsCsv(filter).pipe(toEither((blob) => blob));
  }

  downloadMonthlyStatement(month?: string): Observable<Either<FailureEntity, Blob>> {
    return this.api
      .downloadStatementPdf(...withoutTrailingUndefined(month))
      .pipe(toEither((blob) => blob));
  }
}
