import { Observable } from 'rxjs';
import { RecipientInput, SavedRecipientEntity } from '../../entities/recipient/recipient.entity';
import { RecipientRepository } from '../../repositories/recipient.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Saves a recipient under a nickname. */
export class SaveRecipientUseCase {
  constructor(private readonly repository: RecipientRepository) {}

  execute(request: {
    recipient: RecipientInput;
    nickname: string;
  }): Observable<Either<FailureEntity, SavedRecipientEntity>> {
    return this.repository.save(request.recipient, request.nickname);
  }
}
