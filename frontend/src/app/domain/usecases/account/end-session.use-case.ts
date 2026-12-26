import { Observable } from 'rxjs';
import { AccountRepository } from '../../repositories/account.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Signs one other device out, or all of them without an id. */
export class EndSessionUseCase {
  constructor(private readonly repository: AccountRepository) {}

  execute(params: { id: string | null }): Observable<Either<FailureEntity, void>> {
    return params.id === null
      ? this.repository.endOtherSessions()
      : this.repository.endSession(params.id);
  }
}
