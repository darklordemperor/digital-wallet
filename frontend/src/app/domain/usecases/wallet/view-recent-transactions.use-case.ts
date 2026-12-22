import { Observable } from 'rxjs';
import { TransactionEntity, TransactionFilter } from '../../entities/wallet/transaction.entity';
import { PageEntity } from '../../shared/page.entity';
import { WalletRepository } from '../../repositories/wallet.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** A page of the latest transactions (offset paging). */
export class ViewRecentTransactionsUseCase {
  constructor(private readonly repository: WalletRepository) {}

  execute(
    request: { query?: TransactionFilter & { page?: number; size?: number } } = {},
  ): Observable<Either<FailureEntity, PageEntity<TransactionEntity>>> {
    return this.repository.getTransactions(request.query);
  }
}
