import { Observable } from 'rxjs';
import { TransferReceiptEntity } from '../../entities/transfer/transfer.entity';
import { TransferRepository } from '../../repositories/transfer.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** The receipt of one transfer, worded for the sender or the recipient. */
export class ViewTransferReceiptUseCase {
  constructor(private readonly repository: TransferRepository) {}

  execute(request: {
    transferId: string;
  }): Observable<Either<FailureEntity, TransferReceiptEntity>> {
    return this.repository.getReceipt(request.transferId);
  }
}
