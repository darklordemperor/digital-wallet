import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CardTopupIntentEntity,
  SavedCardEntity,
  StartCardTopupRequest,
} from '../../../domain/entities/card/card-topup.entity';
import { MockEmailEntity } from '../../../domain/entities/mailbox/mock-email.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { IdempotencyKeyProvider } from '../../../domain/shared/idempotency-key.provider';
import { DeleteSavedCardUseCase } from '../../../domain/usecases/card-topup/delete-saved-card.use-case';
import { ListSavedCardsUseCase } from '../../../domain/usecases/card-topup/list-saved-cards.use-case';
import { StartCardTopupUseCase } from '../../../domain/usecases/card-topup/start-card-topup.use-case';
import { VerifyCardTopup3dsUseCase } from '../../../domain/usecases/card-topup/verify-card-topup3ds.use-case';
import { ListMockEmailsUseCase } from '../../../domain/usecases/mailbox/list-mock-emails.use-case';

/** Adapter of the card top-up: saved cards, the 3-D Secure intent and the mock mailbox with its OTP. */
@Injectable({ providedIn: 'root' })
export class CardTopupFacade {
  private readonly listCards = inject(ListSavedCardsUseCase);
  private readonly deleteCard = inject(DeleteSavedCardUseCase);
  private readonly startTopup = inject(StartCardTopupUseCase);
  private readonly verify3ds = inject(VerifyCardTopup3dsUseCase);
  private readonly listMockEmails = inject(ListMockEmailsUseCase);
  private readonly idempotencyKeys = inject(IdempotencyKeyProvider);

  listSavedCards(): Observable<readonly SavedCardEntity[]> {
    return this.listCards.execute().pipe(foldOrThrow());
  }

  deleteSavedCard(cardId: string): Observable<void> {
    return this.deleteCard.execute({ cardId }).pipe(foldOrThrow());
  }

  createCardTopupIntent(
    payload: StartCardTopupRequest,
    idempotencyKey: string,
  ): Observable<CardTopupIntentEntity> {
    return this.startTopup.execute({ card: payload, idempotencyKey }).pipe(foldOrThrow());
  }

  verifyCardTopup3ds(
    intentId: string,
    otp: string,
    simulateDecline?: boolean,
  ): Observable<CardTopupIntentEntity> {
    return this.verify3ds.execute({ intentId, otp, simulateDecline }).pipe(foldOrThrow());
  }

  mockMailbox(limit?: number): Observable<readonly MockEmailEntity[]> {
    return this.listMockEmails.execute({ limit }).pipe(foldOrThrow());
  }

  generateIdempotencyKey(prefix: string): string {
    return this.idempotencyKeys.next(prefix);
  }
}
