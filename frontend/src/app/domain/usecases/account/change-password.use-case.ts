import { Observable } from 'rxjs';
import { AccountRepository } from '../../repositories/account.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Changes the password; every other session is signed out. */
export class ChangePasswordUseCase {
  constructor(private readonly repository: AccountRepository) {}

  execute(request: {
    currentPassword: string;
    newPassword: string;
  }): Observable<Either<FailureEntity, void>> {
    return this.repository.changePassword(request.currentPassword, request.newPassword);
  }
}
