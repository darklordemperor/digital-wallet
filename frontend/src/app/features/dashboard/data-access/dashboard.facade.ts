import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  TransactionEntity,
  TransactionFilter,
} from '../../../domain/entities/wallet/transaction.entity';
import {
  DailySummaryEntity,
  TopupResultEntity,
} from '../../../domain/entities/wallet/wallet.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { IdempotencyKeyProvider } from '../../../domain/shared/idempotency-key.provider';
import { PageEntity } from '../../../domain/shared/page.entity';
import { TopUpWalletUseCase } from '../../../domain/usecases/wallet/top-up-wallet.use-case';
import { ViewDailySummaryUseCase } from '../../../domain/usecases/wallet/view-daily-summary.use-case';
import { ViewRecentTransactionsUseCase } from '../../../domain/usecases/wallet/view-recent-transactions.use-case';

/** Adapter of the dashboard: instant top-up, the 7-day summary chart and the latest transactions. */
@Injectable({ providedIn: 'root' })
export class DashboardFacade {
  private readonly topUpWallet = inject(TopUpWalletUseCase);
  private readonly viewDailySummary = inject(ViewDailySummaryUseCase);
  private readonly viewRecentTransactions = inject(ViewRecentTransactionsUseCase);
  private readonly idempotencyKeys = inject(IdempotencyKeyProvider);

  topup(amount: number, idempotencyKey: string): Observable<TopupResultEntity> {
    return this.topUpWallet.execute({ amount, idempotencyKey }).pipe(foldOrThrow());
  }

  getDailySummary(days?: number): Observable<DailySummaryEntity> {
    return this.viewDailySummary.execute({ days }).pipe(foldOrThrow());
  }

  getTransactions(
    query?: TransactionFilter & { page?: number; size?: number },
  ): Observable<PageEntity<TransactionEntity>> {
    return this.viewRecentTransactions.execute({ query }).pipe(foldOrThrow());
  }

  /** A fresh Idempotency-Key, e.g. `topup-<uuid>`. Reuse it on retries of the same top-up. */
  generateIdempotencyKey(prefix: string): string {
    return this.idempotencyKeys.next(prefix);
  }
}
