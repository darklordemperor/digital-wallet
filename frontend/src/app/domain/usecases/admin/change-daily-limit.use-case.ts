import { Observable } from 'rxjs';
import { DailyLimitEntity } from '../../entities/wallet/wallet.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Sets a wallet's daily limit, or null for the default. */
export class ChangeDailyLimitUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(request: {
    walletId: string;
    dailyLimit: number | null;
    reason: string;
  }): Observable<Either<FailureEntity, DailyLimitEntity>> {
    return this.repository.changeDailyLimit(request.walletId, request.dailyLimit, request.reason);
  }
}
