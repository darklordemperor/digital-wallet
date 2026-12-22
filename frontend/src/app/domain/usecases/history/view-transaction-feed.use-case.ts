import { Observable } from 'rxjs';
import { TransactionFeedEntity, TransactionFilter } from '../../entities/wallet/transaction.entity';
import { WalletRepository } from '../../repositories/wallet.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** One page of the transaction history, newest first (keyset paging with an opaque cursor). */
export class ViewTransactionFeedUseCase {
  constructor(private readonly repository: WalletRepository) {}

  execute(request: {
    filter: TransactionFilter;
    cursor: string | null;
    limit: number;
  }): Observable<Either<FailureEntity, TransactionFeedEntity>> {
    return this.repository.getTransactionFeed(request.filter, {
      cursor: request.cursor,
      limit: request.limit,
    });
  }
}
