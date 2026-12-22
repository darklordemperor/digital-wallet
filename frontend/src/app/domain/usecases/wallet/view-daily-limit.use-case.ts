import { Observable } from 'rxjs';
import { DailyLimitEntity } from '../../entities/wallet/wallet.entity';
import { WalletRepository } from '../../repositories/wallet.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Today's transfer limit and what is left of it. */
export class ViewDailyLimitUseCase {
  constructor(private readonly repository: WalletRepository) {}

  execute(): Observable<Either<FailureEntity, DailyLimitEntity>> {
    return this.repository.getDailyLimit();
  }
}
