import { Observable } from 'rxjs';
import { TransactionFilter } from '../../entities/wallet/transaction.entity';
import { WalletRepository } from '../../repositories/wallet.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Every transaction matching the filter (no paging) as a CSV file. */
export class ExportTransactionsCsvUseCase {
  constructor(private readonly repository: WalletRepository) {}

  execute(request: { filter: TransactionFilter }): Observable<Either<FailureEntity, Blob>> {
    return this.repository.exportTransactionsCsv(request.filter);
  }
}
