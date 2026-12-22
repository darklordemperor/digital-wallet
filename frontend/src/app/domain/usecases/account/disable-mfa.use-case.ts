import { Observable } from 'rxjs';
import { AccountRepository } from '../../repositories/account.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Turns 2FA off (password and a current code required). */
export class DisableMfaUseCase {
  constructor(private readonly repository: AccountRepository) {}

  execute(request: { password: string; code: string }): Observable<Either<FailureEntity, void>> {
    return this.repository.mfaDisable(request.password, request.code);
  }
}
