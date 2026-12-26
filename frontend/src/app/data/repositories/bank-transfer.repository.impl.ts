import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { BankTransferApiService } from '../../core/api/bank-transfer-api.service';
import { BankTransfer } from '../../core/models/wallet.models';
import {
  BankTransferEntity,
  CreateBankTransferRequest,
} from '../../domain/entities/bank-transfer/bank-transfer.entity';
import { TransferOtpEntity } from '../../domain/entities/transfer/transfer.entity';
import { BankTransferRepository } from '../../domain/repositories/bank-transfer.repository';
import { Either } from '../../domain/shared/either';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { toEither } from './to-either';
import { toTransferOtpEntity } from './transfer.repository.mapper';

function toBankTransferEntity(dto: BankTransfer): BankTransferEntity {
  return {
    id: dto.id,
    accountDisplay: dto.accountDisplay,
    amount: dto.amount,
    note: dto.note,
    status: dto.status,
    failureReason: dto.failureReason,
    createdAt: dto.createdAt,
  };
}

/** `BankTransferRepository` over the REST API. */
@Injectable()
export class BankTransferRepositoryImpl extends BankTransferRepository {
  private readonly api = inject(BankTransferApiService);

  list(): Observable<Either<FailureEntity, readonly BankTransferEntity[]>> {
    return this.api.list().pipe(toEither((list) => list.map(toBankTransferEntity)));
  }

  requestOtp(
    accountNumber: string,
    amount: number,
  ): Observable<Either<FailureEntity, TransferOtpEntity>> {
    return this.api.requestOtp(accountNumber, amount).pipe(toEither(toTransferOtpEntity));
  }

  create(
    request: CreateBankTransferRequest,
    idempotencyKey: string,
  ): Observable<Either<FailureEntity, BankTransferEntity>> {
    return this.api.create(request, idempotencyKey).pipe(toEither(toBankTransferEntity));
  }
}
