import { Observable } from 'rxjs';
import { AccountRepository } from '../../repositories/account.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

export class RemovePasskeyUseCase {
  constructor(private readonly repository: AccountRepository) {}

  execute(params: { id: string }): Observable<Either<FailureEntity, void>> {
    return this.repository.removePasskey(params.id);
  }
}
