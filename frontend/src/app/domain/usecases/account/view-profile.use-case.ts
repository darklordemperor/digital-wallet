import { Observable } from 'rxjs';
import { UserProfileEntity } from '../../entities/account/account.entity';
import { AccountRepository } from '../../repositories/account.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** The signed-in user's profile. */
export class ViewProfileUseCase {
  constructor(private readonly repository: AccountRepository) {}

  execute(): Observable<Either<FailureEntity, UserProfileEntity>> {
    return this.repository.getProfile();
  }
}
