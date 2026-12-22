import { Observable } from 'rxjs';
import { Either } from '../shared/either';
import { FailureEntity } from '../shared/failure.entity';
import { PageEntity } from '../shared/page.entity';
import {
  TransactionEntity,
  TransactionFeedEntity,
  TransactionFilter,
} from '../entities/wallet/transaction.entity';
import {
  DailyLimitEntity,
  DailySummaryEntity,
  TopupResultEntity,
  WalletEntity,
} from '../entities/wallet/wallet.entity';

/**
 * Wallet and ledger capabilities (AIS `PaymentBillingRepository`, split by area here).
 * Abstract class so it doubles as the DI token; bound to `WalletRepositoryImpl` in injection.ts.
 */
export abstract class WalletRepository {
  abstract getMyWallet(): Observable<Either<FailureEntity, WalletEntity>>;

  abstract getDailyLimit(): Observable<Either<FailureEntity, DailyLimitEntity>>;

  /** Instant top-up; the same idempotency key on a retry never credits twice. */
  abstract topup(
    amount: number,
    idempotencyKey: string,
  ): Observable<Either<FailureEntity, TopupResultEntity>>;

  abstract getDailySummary(days?: number): Observable<Either<FailureEntity, DailySummaryEntity>>;

  abstract getTransactions(
    query?: TransactionFilter & { page?: number; size?: number },
  ): Observable<Either<FailureEntity, PageEntity<TransactionEntity>>>;

  abstract getTransactionFeed(
    filter: TransactionFilter,
    page: { cursor: string | null; limit: number },
  ): Observable<Either<FailureEntity, TransactionFeedEntity>>;

  abstract exportTransactionsCsv(
    filter: TransactionFilter,
  ): Observable<Either<FailureEntity, Blob>>;

  /** `month` as yyyy-MM; the backend picks the current month when it is omitted. */
  abstract downloadMonthlyStatement(month?: string): Observable<Either<FailureEntity, Blob>>;
}
