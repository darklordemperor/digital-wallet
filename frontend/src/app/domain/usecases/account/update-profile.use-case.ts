import { Observable } from 'rxjs';
import { UpdateProfileRequest, UserProfileEntity } from '../../entities/account/account.entity';
import { AccountRepository } from '../../repositories/account.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Updates name, nickname and avatar. */
export class UpdateProfileUseCase {
  constructor(private readonly repository: AccountRepository) {}

  execute(request: {
    profile: UpdateProfileRequest;
  }): Observable<Either<FailureEntity, UserProfileEntity>> {
    return this.repository.updateProfile(request.profile);
  }
}
