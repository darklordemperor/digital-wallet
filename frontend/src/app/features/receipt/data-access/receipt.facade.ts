import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { BankEntity } from '../../../domain/entities/recipient/recipient.entity';
import {
  FavoriteTransferEntity,
  TransferReceiptEntity,
} from '../../../domain/entities/transfer/transfer.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { ListBanksUseCase } from '../../../domain/usecases/recipient/list-banks.use-case';
import { AddFavoriteTransferUseCase } from '../../../domain/usecases/transfer/add-favorite-transfer.use-case';
import { ViewTransferReceiptUseCase } from '../../../domain/usecases/transfer/view-transfer-receipt.use-case';

/** Adapter of the receipt page: the slip, bank names, and "add to favorites". */
@Injectable({ providedIn: 'root' })
export class ReceiptFacade {
  private readonly viewReceipt = inject(ViewTransferReceiptUseCase);
  private readonly addFavoriteTransfer = inject(AddFavoriteTransferUseCase);
  private readonly listBanks = inject(ListBanksUseCase);

  getReceipt(transferId: string): Observable<TransferReceiptEntity> {
    return this.viewReceipt.execute({ transferId }).pipe(foldOrThrow());
  }

  addFavorite(transferId: string, nickname: string | null): Observable<FavoriteTransferEntity> {
    return this.addFavoriteTransfer.execute({ transferId, nickname }).pipe(foldOrThrow());
  }

  banks(): Observable<readonly BankEntity[]> {
    return this.listBanks.execute().pipe(foldOrThrow());
  }
}
