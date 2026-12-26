import { Observable } from 'rxjs';
import { SessionEntity } from '../../entities/account/account.entity';
import { AccountRepository } from '../../repositories/account.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** The devices the user is signed in on. */
export class ListSessionsUseCase {
  constructor(private readonly repository: AccountRepository) {}

  execute(): Observable<Either<FailureEntity, readonly SessionEntity[]>> {
    return this.repository.sessions();
  }
}
