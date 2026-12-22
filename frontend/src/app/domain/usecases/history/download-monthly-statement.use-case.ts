import { Observable } from 'rxjs';
import { WalletRepository } from '../../repositories/wallet.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** The monthly statement PDF for `month` (yyyy-MM). */
export class DownloadMonthlyStatementUseCase {
  constructor(private readonly repository: WalletRepository) {}

  execute(request: { month?: string }): Observable<Either<FailureEntity, Blob>> {
    return this.repository.downloadMonthlyStatement(request.month);
  }
}
