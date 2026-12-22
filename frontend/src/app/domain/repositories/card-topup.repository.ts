import { Observable } from 'rxjs';
import { Either } from '../shared/either';
import { FailureEntity } from '../shared/failure.entity';
import {
  CardTopupIntentEntity,
  SavedCardEntity,
  StartCardTopupRequest,
} from '../entities/card/card-topup.entity';

/** Card top-up with 3-D Secure and saved cards. Bound to `CardTopupRepositoryImpl`. */
export abstract class CardTopupRepository {
  abstract listSavedCards(): Observable<Either<FailureEntity, readonly SavedCardEntity[]>>;

  abstract deleteSavedCard(cardId: string): Observable<Either<FailureEntity, void>>;

  abstract startTopup(
    request: StartCardTopupRequest,
    idempotencyKey: string,
  ): Observable<Either<FailureEntity, CardTopupIntentEntity>>;

  abstract verify3ds(
    intentId: string,
    otp: string,
    simulateDecline?: boolean,
  ): Observable<Either<FailureEntity, CardTopupIntentEntity>>;
}
