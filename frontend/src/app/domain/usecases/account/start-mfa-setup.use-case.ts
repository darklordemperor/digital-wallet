import { Observable } from 'rxjs';
import { MfaSetupEntity } from '../../entities/account/account.entity';
import { AccountRepository } from '../../repositories/account.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Creates the secret to scan into an authenticator app. */
export class StartMfaSetupUseCase {
  constructor(private readonly repository: AccountRepository) {}

  execute(): Observable<Either<FailureEntity, MfaSetupEntity>> {
    return this.repository.mfaSetup();
  }
}
