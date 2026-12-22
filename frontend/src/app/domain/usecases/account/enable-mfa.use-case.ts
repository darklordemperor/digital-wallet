import { Observable } from 'rxjs';
import { AccountRepository } from '../../repositories/account.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Turns 2FA on with a first code; returns one-time recovery codes. */
export class EnableMfaUseCase {
  constructor(private readonly repository: AccountRepository) {}

  execute(request: {
    code: string;
  }): Observable<Either<FailureEntity, { readonly recoveryCodes: readonly string[] }>> {
    return this.repository.mfaEnable(request.code);
  }
}
