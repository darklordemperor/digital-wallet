import { Observable } from 'rxjs';
import { TransferOtpEntity } from '../../entities/transfer/transfer.entity';
import { BankTransferRepository } from '../../repositories/bank-transfer.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Asks for the one-time code that confirms a transfer to another bank. */
export class RequestBankTransferOtpUseCase {
  constructor(private readonly repository: BankTransferRepository) {}

  execute(request: {
    accountNumber: string;
    amount: number;
  }): Observable<Either<FailureEntity, TransferOtpEntity>> {
    return this.repository.requestOtp(request.accountNumber, request.amount);
  }
}
