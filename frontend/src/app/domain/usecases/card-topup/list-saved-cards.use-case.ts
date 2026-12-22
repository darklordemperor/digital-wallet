import { Observable } from 'rxjs';
import { SavedCardEntity } from '../../entities/card/card-topup.entity';
import { CardTopupRepository } from '../../repositories/card-topup.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Cards saved for later top-ups. */
export class ListSavedCardsUseCase {
  constructor(private readonly repository: CardTopupRepository) {}

  execute(): Observable<Either<FailureEntity, readonly SavedCardEntity[]>> {
    return this.repository.listSavedCards();
  }
}
