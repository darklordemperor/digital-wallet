import { Observable } from 'rxjs';
import { WalletStatusChangeEntity } from '../../entities/admin/admin.entity';
import { WalletStatus } from '../../entities/wallet/wallet.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Freezes or unfreezes a wallet (reason kept in the audit log). */
export class ChangeWalletStatusUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(request: {
    walletId: string;
    status: WalletStatus;
    reason: string;
  }): Observable<Either<FailureEntity, WalletStatusChangeEntity>> {
    return this.repository.changeWalletStatus(request.walletId, request.status, request.reason);
  }
}
