import { Observable } from 'rxjs';
import { FavoriteTransferEntity } from '../../entities/transfer/transfer.entity';
import { TransferRepository } from '../../repositories/transfer.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Favorite transfers shown as shortcuts. */
export class ListFavoriteTransfersUseCase {
  constructor(private readonly repository: TransferRepository) {}

  execute(): Observable<Either<FailureEntity, readonly FavoriteTransferEntity[]>> {
    return this.repository.listFavorites();
  }
}
