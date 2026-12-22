import { Observable } from 'rxjs';
import { TransferRepository } from '../../repositories/transfer.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Removes a favorite transfer. */
export class DeleteFavoriteTransferUseCase {
  constructor(private readonly repository: TransferRepository) {}

  execute(request: { id: string }): Observable<Either<FailureEntity, void>> {
    return this.repository.deleteFavorite(request.id);
  }
}
