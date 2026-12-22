import { Observable } from 'rxjs';
import { FavoriteTransferEntity } from '../../entities/transfer/transfer.entity';
import { TransferRepository } from '../../repositories/transfer.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Saves a completed transfer as a favorite. */
export class AddFavoriteTransferUseCase {
  constructor(private readonly repository: TransferRepository) {}

  execute(request: {
    transferId: string;
    nickname: string | null;
  }): Observable<Either<FailureEntity, FavoriteTransferEntity>> {
    return this.repository.addFavorite(request.transferId, request.nickname);
  }
}
