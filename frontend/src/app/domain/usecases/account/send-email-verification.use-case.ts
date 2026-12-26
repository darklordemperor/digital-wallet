import { Observable } from 'rxjs';
import { AccountRepository } from '../../repositories/account.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Sends the link that confirms the email address again. */
export class SendEmailVerificationUseCase {
  constructor(private readonly repository: AccountRepository) {}

  execute(): Observable<Either<FailureEntity, void>> {
    return this.repository.sendEmailVerification();
  }
}
