import { Observable } from 'rxjs';
import { RecipientInput } from '../../entities/recipient/recipient.entity';
import { TransferResultEntity } from '../../entities/transfer/transfer.entity';
import { TransferRepository } from '../../repositories/transfer.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Moves the money; the same idempotency key on a retry replays the result instead of paying twice. */
export class SendTransferUseCase {
  constructor(private readonly repository: TransferRepository) {}

  execute(request: {
    recipient: RecipientInput;
    amount: number;
    note: string | null;
    idempotencyKey: string;
    otp?: string;
    otpChallengeId?: string | null;
  }): Observable<Either<FailureEntity, TransferResultEntity>> {
    return this.repository.transfer(
      request.recipient,
      request.amount,
      request.note,
      request.idempotencyKey,
      request.otp,
      request.otpChallengeId,
    );
  }
}
