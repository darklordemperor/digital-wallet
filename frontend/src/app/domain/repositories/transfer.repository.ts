import { Observable } from 'rxjs';
import { Either } from '../shared/either';
import { FailureEntity } from '../shared/failure.entity';
import { RecipientInput } from '../entities/recipient/recipient.entity';
import {
  FavoriteTransferEntity,
  TransferOtpEntity,
  TransferReceiptEntity,
  TransferResultEntity,
} from '../entities/transfer/transfer.entity';

/** Sending money, receipts and favorite transfers. Bound to `TransferRepositoryImpl`. */
export abstract class TransferRepository {
  abstract requestOtp(
    recipient: RecipientInput,
    amount: number,
  ): Observable<Either<FailureEntity, TransferOtpEntity>>;

  /**
   * Moves the money. The same idempotency key with or without the code is one transfer: a retry replays the
   * original result instead of paying twice.
   */
  abstract transfer(
    recipient: RecipientInput,
    amount: number,
    note: string | null,
    idempotencyKey: string,
    otp?: string,
    otpChallengeId?: string | null,
  ): Observable<Either<FailureEntity, TransferResultEntity>>;

  abstract getReceipt(transferId: string): Observable<Either<FailureEntity, TransferReceiptEntity>>;

  abstract listFavorites(): Observable<Either<FailureEntity, readonly FavoriteTransferEntity[]>>;

  abstract addFavorite(
    transferId: string,
    nickname: string | null,
  ): Observable<Either<FailureEntity, FavoriteTransferEntity>>;

  abstract deleteFavorite(id: string): Observable<Either<FailureEntity, void>>;
}
