import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  BankTransferEntity,
  CreateBankTransferRequest,
} from '../../../domain/entities/bank-transfer/bank-transfer.entity';
import { MockEmailEntity } from '../../../domain/entities/mailbox/mock-email.entity';
import { TransferOtpEntity } from '../../../domain/entities/transfer/transfer.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { IdempotencyKeyProvider } from '../../../domain/shared/idempotency-key.provider';
import { CreateBankTransferUseCase } from '../../../domain/usecases/bank-transfer/create-bank-transfer.use-case';
import { ListBankTransfersUseCase } from '../../../domain/usecases/bank-transfer/list-bank-transfers.use-case';
import { RequestBankTransferOtpUseCase } from '../../../domain/usecases/bank-transfer/request-bank-transfer-otp.use-case';
import { ListMockEmailsUseCase } from '../../../domain/usecases/mailbox/list-mock-emails.use-case';

/** Adapter of the panel for transfers to another bank. */
@Injectable({ providedIn: 'root' })
export class BankTransfersFacade {
  private readonly listTransfers = inject(ListBankTransfersUseCase);
  private readonly requestCode = inject(RequestBankTransferOtpUseCase);
  private readonly createTransfer = inject(CreateBankTransferUseCase);
  private readonly listMockEmails = inject(ListMockEmailsUseCase);
  private readonly idempotencyKeys = inject(IdempotencyKeyProvider);

  list(): Observable<readonly BankTransferEntity[]> {
    return this.listTransfers.execute().pipe(foldOrThrow());
  }

  requestOtp(accountNumber: string, amount: number): Observable<TransferOtpEntity> {
    return this.requestCode.execute({ accountNumber, amount }).pipe(foldOrThrow());
  }

  create(
    transfer: CreateBankTransferRequest,
    idempotencyKey: string,
  ): Observable<BankTransferEntity> {
    return this.createTransfer.execute({ transfer, idempotencyKey }).pipe(foldOrThrow());
  }

  mockMailbox(limit?: number): Observable<readonly MockEmailEntity[]> {
    return this.listMockEmails.execute({ limit }).pipe(foldOrThrow());
  }

  newKey(): string {
    return this.idempotencyKeys.next('bank');
  }
}
