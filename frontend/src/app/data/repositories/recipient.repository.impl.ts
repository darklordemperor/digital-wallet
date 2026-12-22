import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Either } from '../../domain/shared/either';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { RecipientApiService } from '../../core/api/recipient-api.service';
import {
  BankEntity,
  PaymentAliasEntity,
  RecipientInput,
  RecipientPreviewEntity,
  SavedRecipientEntity,
} from '../../domain/entities/recipient/recipient.entity';
import { RecipientRepository } from '../../domain/repositories/recipient.repository';
import {
  toBankEntity,
  toPaymentAliasEntity,
  toRecipientPreviewEntity,
  toSavedRecipientEntity,
} from './recipient.repository.mapper';
import { toEither, toVoid, withoutTrailingUndefined } from './to-either';

/** `RecipientRepository` over the REST API. */
@Injectable()
export class RecipientRepositoryImpl extends RecipientRepository {
  private readonly api = inject(RecipientApiService);

  banks(): Observable<Either<FailureEntity, readonly BankEntity[]>> {
    return this.api.banks().pipe(toEither((list) => list.map(toBankEntity)));
  }

  lookup(recipient: RecipientInput): Observable<Either<FailureEntity, RecipientPreviewEntity>> {
    return this.api.lookup(recipient).pipe(toEither(toRecipientPreviewEntity));
  }

  listSaved(): Observable<Either<FailureEntity, readonly SavedRecipientEntity[]>> {
    return this.api.listSaved().pipe(toEither((list) => list.map(toSavedRecipientEntity)));
  }

  searchSaved(
    query: string,
    bankCode: string,
    limit?: number,
  ): Observable<Either<FailureEntity, readonly SavedRecipientEntity[]>> {
    return this.api
      .searchSaved(...withoutTrailingUndefined(query, bankCode, limit))
      .pipe(toEither((list) => list.map(toSavedRecipientEntity)));
  }

  save(
    recipient: RecipientInput,
    nickname: string,
  ): Observable<Either<FailureEntity, SavedRecipientEntity>> {
    return this.api.save(recipient, nickname).pipe(toEither(toSavedRecipientEntity));
  }

  deleteSaved(id: string): Observable<Either<FailureEntity, void>> {
    return this.api.deleteSaved(id).pipe(toEither(toVoid));
  }

  listAliases(): Observable<Either<FailureEntity, readonly PaymentAliasEntity[]>> {
    return this.api.listAliases().pipe(toEither((list) => list.map(toPaymentAliasEntity)));
  }

  linkAlias(recipient: RecipientInput): Observable<Either<FailureEntity, PaymentAliasEntity>> {
    return this.api.linkAlias(recipient).pipe(toEither(toPaymentAliasEntity));
  }

  unlinkAlias(id: string): Observable<Either<FailureEntity, void>> {
    return this.api.unlinkAlias(id).pipe(toEither(toVoid));
  }
}
