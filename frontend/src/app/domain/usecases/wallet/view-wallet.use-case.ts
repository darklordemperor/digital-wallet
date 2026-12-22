import { Observable } from 'rxjs';
import { WalletEntity } from '../../entities/wallet/wallet.entity';
import { WalletRepository } from '../../repositories/wallet.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** The signed-in user's wallet and balance. */
export class ViewWalletUseCase {
  constructor(private readonly repository: WalletRepository) {}

  execute(): Observable<Either<FailureEntity, WalletEntity>> {
    return this.repository.getMyWallet();
  }
}
