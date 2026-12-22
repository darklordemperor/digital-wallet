import { Observable } from 'rxjs';
import { TopupResultEntity } from '../../entities/wallet/wallet.entity';
import { WalletRepository } from '../../repositories/wallet.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Instant top-up; a retry with the same idempotency key never credits twice. */
export class TopUpWalletUseCase {
  constructor(private readonly repository: WalletRepository) {}

  execute(request: {
    amount: number;
    idempotencyKey: string;
  }): Observable<Either<FailureEntity, TopupResultEntity>> {
    return this.repository.topup(request.amount, request.idempotencyKey);
  }
}
