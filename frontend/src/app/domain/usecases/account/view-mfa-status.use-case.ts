import { Observable } from 'rxjs';
import { MfaStatusEntity } from '../../entities/account/account.entity';
import { AccountRepository } from '../../repositories/account.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Whether two-factor authentication is on. */
export class ViewMfaStatusUseCase {
  constructor(private readonly repository: AccountRepository) {}

  execute(): Observable<Either<FailureEntity, MfaStatusEntity>> {
    return this.repository.mfaStatus();
  }
}
