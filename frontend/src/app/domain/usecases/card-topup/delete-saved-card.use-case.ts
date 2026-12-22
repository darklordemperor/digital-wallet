import { Observable } from 'rxjs';
import { CardTopupRepository } from '../../repositories/card-topup.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Removes a saved card. */
export class DeleteSavedCardUseCase {
  constructor(private readonly repository: CardTopupRepository) {}

  execute(request: { cardId: string }): Observable<Either<FailureEntity, void>> {
    return this.repository.deleteSavedCard(request.cardId);
  }
}
