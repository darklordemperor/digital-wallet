import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Either } from '../../domain/shared/either';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { WalletApiService } from '../../core/api/wallet-api.service';
import { MockEmailEntity } from '../../domain/entities/mailbox/mock-email.entity';
import { MailboxRepository } from '../../domain/repositories/mailbox.repository';
import { toMockEmailEntity } from './mailbox.repository.mapper';
import { toEither, withoutTrailingUndefined } from './to-either';

/** `MailboxRepository` over the REST API. */
@Injectable()
export class MailboxRepositoryImpl extends MailboxRepository {
  private readonly api = inject(WalletApiService);

  listEmails(limit?: number): Observable<Either<FailureEntity, readonly MockEmailEntity[]>> {
    return this.api
      .mockMailbox(...withoutTrailingUndefined(limit))
      .pipe(toEither((list) => list.map(toMockEmailEntity)));
  }
}
