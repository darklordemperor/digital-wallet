import { Observable } from 'rxjs';
import { RecipientInput } from '../../entities/recipient/recipient.entity';
import { TransferOtpEntity } from '../../entities/transfer/transfer.entity';
import { TransferRepository } from '../../repositories/transfer.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Asks how this transfer must be confirmed and sends the code when one is needed. */
export class RequestTransferOtpUseCase {
  constructor(private readonly repository: TransferRepository) {}

  execute(request: {
    recipient: RecipientInput;
    amount: number;
  }): Observable<Either<FailureEntity, TransferOtpEntity>> {
    return this.repository.requestOtp(request.recipient, request.amount);
  }
}
