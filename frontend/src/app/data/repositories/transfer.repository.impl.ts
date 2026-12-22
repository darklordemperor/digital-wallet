import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Either } from '../../domain/shared/either';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { WalletApiService } from '../../core/api/wallet-api.service';
import { RecipientInput } from '../../domain/entities/recipient/recipient.entity';
import {
  FavoriteTransferEntity,
  TransferOtpEntity,
  TransferReceiptEntity,
  TransferResultEntity,
} from '../../domain/entities/transfer/transfer.entity';
import { TransferRepository } from '../../domain/repositories/transfer.repository';
import { toEither, toVoid, withoutTrailingUndefined } from './to-either';
import {
  toFavoriteTransferEntity,
  toTransferOtpEntity,
  toTransferReceiptEntity,
  toTransferResultEntity,
} from './transfer.repository.mapper';

/** `TransferRepository` over the REST API. */
@Injectable()
export class TransferRepositoryImpl extends TransferRepository {
  private readonly api = inject(WalletApiService);

  requestOtp(
    recipient: RecipientInput,
    amount: number,
  ): Observable<Either<FailureEntity, TransferOtpEntity>> {
    return this.api.requestTransferOtp(recipient, amount).pipe(toEither(toTransferOtpEntity));
  }

  transfer(
    recipient: RecipientInput,
    amount: number,
    note: string | null,
    idempotencyKey: string,
    otp?: string,
    otpChallengeId?: string | null,
  ): Observable<Either<FailureEntity, TransferResultEntity>> {
    // Without a code the call is sent with four arguments, exactly as before the code step.
    return this.api
      .transfer(
        ...withoutTrailingUndefined(recipient, amount, note, idempotencyKey, otp, otpChallengeId),
      )
      .pipe(toEither(toTransferResultEntity));
  }

  getReceipt(transferId: string): Observable<Either<FailureEntity, TransferReceiptEntity>> {
    return this.api.getReceipt(transferId).pipe(toEither(toTransferReceiptEntity));
  }

  listFavorites(): Observable<Either<FailureEntity, readonly FavoriteTransferEntity[]>> {
    return this.api.listFavorites().pipe(toEither((list) => list.map(toFavoriteTransferEntity)));
  }

  addFavorite(
    transferId: string,
    nickname: string | null,
  ): Observable<Either<FailureEntity, FavoriteTransferEntity>> {
    return this.api.addFavorite(transferId, nickname).pipe(toEither(toFavoriteTransferEntity));
  }

  deleteFavorite(id: string): Observable<Either<FailureEntity, void>> {
    return this.api.deleteFavorite(id).pipe(toEither(toVoid));
  }
}
