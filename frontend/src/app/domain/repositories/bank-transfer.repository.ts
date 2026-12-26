import { Observable } from 'rxjs';
import {
  BankTransferEntity,
  CreateBankTransferRequest,
} from '../entities/bank-transfer/bank-transfer.entity';
import { TransferOtpEntity } from '../entities/transfer/transfer.entity';
import { Either } from '../shared/either';
import { FailureEntity } from '../shared/failure.entity';

/** Transfers to another bank. Bound to `BankTransferRepositoryImpl`. */
export abstract class BankTransferRepository {
  abstract list(): Observable<Either<FailureEntity, readonly BankTransferEntity[]>>;

  abstract requestOtp(
    accountNumber: string,
    amount: number,
  ): Observable<Either<FailureEntity, TransferOtpEntity>>;

  abstract create(
    request: CreateBankTransferRequest,
    idempotencyKey: string,
  ): Observable<Either<FailureEntity, BankTransferEntity>>;
}
