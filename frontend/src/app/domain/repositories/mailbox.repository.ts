import { Observable } from 'rxjs';
import { Either } from '../shared/either';
import { FailureEntity } from '../shared/failure.entity';
import { MockEmailEntity } from '../entities/mailbox/mock-email.entity';

/** The simulated mailbox. Bound to `MailboxRepositoryImpl`. */
export abstract class MailboxRepository {
  /** Newest first. */
  abstract listEmails(
    limit?: number,
  ): Observable<Either<FailureEntity, readonly MockEmailEntity[]>>;
}
