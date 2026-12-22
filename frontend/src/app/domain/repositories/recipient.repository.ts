import { Observable } from 'rxjs';
import { Either } from '../shared/either';
import { FailureEntity } from '../shared/failure.entity';
import {
  BankEntity,
  PaymentAliasEntity,
  RecipientInput,
  RecipientPreviewEntity,
  SavedRecipientEntity,
} from '../entities/recipient/recipient.entity';

/** Banks, recipient lookup, saved recipients and the user's own aliases. Bound to `RecipientRepositoryImpl`. */
export abstract class RecipientRepository {
  abstract banks(): Observable<Either<FailureEntity, readonly BankEntity[]>>;

  abstract lookup(
    recipient: RecipientInput,
  ): Observable<Either<FailureEntity, RecipientPreviewEntity>>;

  abstract listSaved(): Observable<Either<FailureEntity, readonly SavedRecipientEntity[]>>;

  /** Autocomplete over the caller's own saved recipients only. */
  abstract searchSaved(
    query: string,
    bankCode: string,
    limit?: number,
  ): Observable<Either<FailureEntity, readonly SavedRecipientEntity[]>>;

  abstract save(
    recipient: RecipientInput,
    nickname: string,
  ): Observable<Either<FailureEntity, SavedRecipientEntity>>;

  abstract deleteSaved(id: string): Observable<Either<FailureEntity, void>>;

  abstract listAliases(): Observable<Either<FailureEntity, readonly PaymentAliasEntity[]>>;

  abstract linkAlias(
    recipient: RecipientInput,
  ): Observable<Either<FailureEntity, PaymentAliasEntity>>;

  abstract unlinkAlias(id: string): Observable<Either<FailureEntity, void>>;
}
