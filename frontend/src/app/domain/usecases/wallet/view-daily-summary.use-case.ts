import { Observable } from 'rxjs';
import { DailySummaryEntity } from '../../entities/wallet/wallet.entity';
import { WalletRepository } from '../../repositories/wallet.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Money in / out per day for the dashboard chart. */
export class ViewDailySummaryUseCase {
  constructor(private readonly repository: WalletRepository) {}

  execute(request: { days?: number } = {}): Observable<Either<FailureEntity, DailySummaryEntity>> {
    return this.repository.getDailySummary(request.days);
  }
}
