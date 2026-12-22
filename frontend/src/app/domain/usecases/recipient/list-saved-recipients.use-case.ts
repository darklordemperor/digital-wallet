import { Observable } from 'rxjs';
import { SavedRecipientEntity } from '../../entities/recipient/recipient.entity';
import { RecipientRepository } from '../../repositories/recipient.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** The user's saved recipients. */
export class ListSavedRecipientsUseCase {
  constructor(private readonly repository: RecipientRepository) {}

  execute(): Observable<Either<FailureEntity, readonly SavedRecipientEntity[]>> {
    return this.repository.listSaved();
  }
}
