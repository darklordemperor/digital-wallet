import { Observable } from 'rxjs';
import { PasskeyEntity } from '../../entities/account/account.entity';
import { AccountRepository } from '../../repositories/account.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

export class ListPasskeysUseCase {
  constructor(private readonly repository: AccountRepository) {}

  execute(): Observable<Either<FailureEntity, readonly PasskeyEntity[]>> {
    return this.repository.passkeys();
  }
}
