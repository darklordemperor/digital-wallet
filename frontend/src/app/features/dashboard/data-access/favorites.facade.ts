import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { FavoriteTransferEntity } from '../../../domain/entities/transfer/transfer.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { DeleteFavoriteTransferUseCase } from '../../../domain/usecases/transfer/delete-favorite-transfer.use-case';
import { ListFavoriteTransfersUseCase } from '../../../domain/usecases/transfer/list-favorite-transfers.use-case';

/** Adapter of the dashboard favorites (one-tap transfer shortcuts). */
@Injectable({ providedIn: 'root' })
export class FavoritesFacade {
  private readonly listFavoriteTransfers = inject(ListFavoriteTransfersUseCase);
  private readonly deleteFavoriteTransfer = inject(DeleteFavoriteTransferUseCase);

  listFavorites(): Observable<readonly FavoriteTransferEntity[]> {
    return this.listFavoriteTransfers.execute().pipe(foldOrThrow());
  }

  deleteFavorite(id: string): Observable<void> {
    return this.deleteFavoriteTransfer.execute({ id }).pipe(foldOrThrow());
  }
}
