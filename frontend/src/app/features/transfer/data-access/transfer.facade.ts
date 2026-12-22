import { Injectable, inject } from '@angular/core';
import { EMPTY, Observable } from 'rxjs';
import { UserProfileEntity } from '../../../domain/entities/account/account.entity';
import { MockEmailEntity } from '../../../domain/entities/mailbox/mock-email.entity';
import {
  BankEntity,
  RecipientInput,
  RecipientPreviewEntity,
  SavedRecipientEntity,
} from '../../../domain/entities/recipient/recipient.entity';
import {
  FavoriteTransferEntity,
  TransferOtpEntity,
  TransferResultEntity,
} from '../../../domain/entities/transfer/transfer.entity';
import { DailyLimitEntity } from '../../../domain/entities/wallet/wallet.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { IdempotencyKeyProvider } from '../../../domain/shared/idempotency-key.provider';
import { ViewProfileUseCase } from '../../../domain/usecases/account/view-profile.use-case';
import { ListMockEmailsUseCase } from '../../../domain/usecases/mailbox/list-mock-emails.use-case';
import { ListBanksUseCase } from '../../../domain/usecases/recipient/list-banks.use-case';
import { ListSavedRecipientsUseCase } from '../../../domain/usecases/recipient/list-saved-recipients.use-case';
import { LookUpRecipientUseCase } from '../../../domain/usecases/recipient/look-up-recipient.use-case';
import { SaveRecipientUseCase } from '../../../domain/usecases/recipient/save-recipient.use-case';
import { ListFavoriteTransfersUseCase } from '../../../domain/usecases/transfer/list-favorite-transfers.use-case';
import { RequestTransferOtpUseCase } from '../../../domain/usecases/transfer/request-transfer-otp.use-case';
import { SendTransferUseCase } from '../../../domain/usecases/transfer/send-transfer.use-case';
import { ViewDailyLimitUseCase } from '../../../domain/usecases/wallet/view-daily-limit.use-case';

/**
 * Adapter of the transfer page (AIS `*Adapter`): calls the use cases and unwraps their Either. A failure
 * arrives as the Observable error, a domain FailureEntity (outcome unknown, code, message, ...).
 */
@Injectable({ providedIn: 'root' })
export class TransferFacade {
  private readonly listBanks = inject(ListBanksUseCase);
  private readonly lookUpRecipient = inject(LookUpRecipientUseCase);
  private readonly listSavedRecipients = inject(ListSavedRecipientsUseCase);
  private readonly saveRecipient = inject(SaveRecipientUseCase);
  private readonly requestOtp = inject(RequestTransferOtpUseCase);
  private readonly sendTransfer = inject(SendTransferUseCase);
  private readonly viewDailyLimit = inject(ViewDailyLimitUseCase);
  private readonly listFavoriteTransfers = inject(ListFavoriteTransfersUseCase);
  private readonly listMockEmails = inject(ListMockEmailsUseCase);
  private readonly viewProfile = inject(ViewProfileUseCase, { optional: true });
  private readonly idempotencyKeys = inject(IdempotencyKeyProvider);

  banks(): Observable<readonly BankEntity[]> {
    return this.listBanks.execute().pipe(foldOrThrow());
  }

  lookup(recipient: RecipientInput): Observable<RecipientPreviewEntity> {
    return this.lookUpRecipient.execute({ recipient }).pipe(foldOrThrow());
  }

  listSaved(): Observable<readonly SavedRecipientEntity[]> {
    return this.listSavedRecipients.execute().pipe(foldOrThrow());
  }

  save(recipient: RecipientInput, nickname: string): Observable<SavedRecipientEntity> {
    return this.saveRecipient.execute({ recipient, nickname }).pipe(foldOrThrow());
  }

  requestTransferOtp(recipient: RecipientInput, amount: number): Observable<TransferOtpEntity> {
    return this.requestOtp.execute({ recipient, amount }).pipe(foldOrThrow());
  }

  /** The OTP and challenge id are only sent when given (same idempotency key either way). */
  transfer(
    recipient: RecipientInput,
    amount: number,
    note: string | null,
    idempotencyKey: string,
    otp?: string,
    otpChallengeId?: string | null,
  ): Observable<TransferResultEntity> {
    return this.sendTransfer
      .execute({ recipient, amount, note, idempotencyKey, otp, otpChallengeId })
      .pipe(foldOrThrow());
  }

  getDailyLimit(): Observable<DailyLimitEntity> {
    return this.viewDailyLimit.execute().pipe(foldOrThrow());
  }

  listFavorites(): Observable<readonly FavoriteTransferEntity[]> {
    return this.listFavoriteTransfers.execute().pipe(foldOrThrow());
  }

  mockMailbox(limit?: number): Observable<readonly MockEmailEntity[]> {
    return this.listMockEmails.execute({ limit }).pipe(foldOrThrow());
  }

  /** Completes without a value when profiles are not available (same as not asking). */
  getProfile(): Observable<UserProfileEntity> {
    return this.viewProfile ? this.viewProfile.execute().pipe(foldOrThrow()) : EMPTY;
  }

  /** A fresh Idempotency-Key: generated once per transfer, reused on retries, renewed on edit. */
  generateIdempotencyKey(prefix: string): string {
    return this.idempotencyKeys.next(prefix);
  }
}
