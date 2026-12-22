import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Either } from '../../domain/shared/either';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { WalletApiService } from '../../core/api/wallet-api.service';
import {
  CardTopupIntentEntity,
  SavedCardEntity,
  StartCardTopupRequest,
} from '../../domain/entities/card/card-topup.entity';
import { CardTopupRepository } from '../../domain/repositories/card-topup.repository';
import { toCardTopupIntentEntity, toSavedCardEntity } from './card-topup.repository.mapper';
import { toEither, toVoid, withoutTrailingUndefined } from './to-either';

/** `CardTopupRepository` over the REST API. */
@Injectable()
export class CardTopupRepositoryImpl extends CardTopupRepository {
  private readonly api = inject(WalletApiService);

  listSavedCards(): Observable<Either<FailureEntity, readonly SavedCardEntity[]>> {
    return this.api.listSavedCards().pipe(toEither((list) => list.map(toSavedCardEntity)));
  }

  deleteSavedCard(cardId: string): Observable<Either<FailureEntity, void>> {
    return this.api.deleteSavedCard(cardId).pipe(toEither(toVoid));
  }

  startTopup(
    request: StartCardTopupRequest,
    idempotencyKey: string,
  ): Observable<Either<FailureEntity, CardTopupIntentEntity>> {
    return this.api
      .createCardTopupIntent({ ...request }, idempotencyKey)
      .pipe(toEither(toCardTopupIntentEntity));
  }

  verify3ds(
    intentId: string,
    otp: string,
    simulateDecline?: boolean,
  ): Observable<Either<FailureEntity, CardTopupIntentEntity>> {
    return this.api
      .verifyCardTopup3ds(...withoutTrailingUndefined(intentId, otp, simulateDecline))
      .pipe(toEither(toCardTopupIntentEntity));
  }
}
