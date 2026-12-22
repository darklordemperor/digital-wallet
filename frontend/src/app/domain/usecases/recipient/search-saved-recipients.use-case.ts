import { Observable } from 'rxjs';
import { SavedRecipientEntity } from '../../entities/recipient/recipient.entity';
import { RecipientRepository } from '../../repositories/recipient.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Autocomplete over the user's own saved recipients. */
export class SearchSavedRecipientsUseCase {
  constructor(private readonly repository: RecipientRepository) {}

  execute(request: {
    query: string;
    bankCode: string;
    limit?: number;
  }): Observable<Either<FailureEntity, readonly SavedRecipientEntity[]>> {
    return this.repository.searchSaved(request.query, request.bankCode, request.limit);
  }
}
