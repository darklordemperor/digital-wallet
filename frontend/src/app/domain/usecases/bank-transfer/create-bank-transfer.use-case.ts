import { Observable } from 'rxjs';
import {
  BankTransferEntity,
  CreateBankTransferRequest,
} from '../../entities/bank-transfer/bank-transfer.entity';
import { BankTransferRepository } from '../../repositories/bank-transfer.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Sends money to another bank. It ends later: the result is PENDING. */
export class CreateBankTransferUseCase {
  constructor(private readonly repository: BankTransferRepository) {}

  execute(request: {
    transfer: CreateBankTransferRequest;
    idempotencyKey: string;
  }): Observable<Either<FailureEntity, BankTransferEntity>> {
    return this.repository.create(request.transfer, request.idempotencyKey);
  }
}
