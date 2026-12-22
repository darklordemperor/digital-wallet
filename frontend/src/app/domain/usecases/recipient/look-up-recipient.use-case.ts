import { Observable } from 'rxjs';
import { RecipientInput, RecipientPreviewEntity } from '../../entities/recipient/recipient.entity';
import { RecipientRepository } from '../../repositories/recipient.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Who the money would reach (masked), checked before the user confirms. */
export class LookUpRecipientUseCase {
  constructor(private readonly repository: RecipientRepository) {}

  execute(request: {
    recipient: RecipientInput;
  }): Observable<Either<FailureEntity, RecipientPreviewEntity>> {
    return this.repository.lookup(request.recipient);
  }
}
