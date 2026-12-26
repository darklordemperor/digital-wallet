import { Observable } from 'rxjs';
import { BankTransferEntity } from '../../entities/bank-transfer/bank-transfer.entity';
import { BankTransferRepository } from '../../repositories/bank-transfer.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** The user's latest transfers to another bank. */
export class ListBankTransfersUseCase {
  constructor(private readonly repository: BankTransferRepository) {}

  execute(): Observable<Either<FailureEntity, readonly BankTransferEntity[]>> {
    return this.repository.list();
  }
}
