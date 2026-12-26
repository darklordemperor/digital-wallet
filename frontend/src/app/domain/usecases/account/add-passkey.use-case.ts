import { Observable } from 'rxjs';
import { AccountRepository } from '../../repositories/account.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Asks the device for a new passkey and registers it. The password proves that the owner is at the device. */
export class AddPasskeyUseCase {
  constructor(private readonly repository: AccountRepository) {}

  execute(params: { password: string; name: string }): Observable<Either<FailureEntity, void>> {
    return this.repository.addPasskey(params.password, params.name);
  }
}
