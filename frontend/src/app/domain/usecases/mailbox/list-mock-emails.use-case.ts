import { Observable } from 'rxjs';
import { MockEmailEntity } from '../../entities/mailbox/mock-email.entity';
import { MailboxRepository } from '../../repositories/mailbox.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** The simulated mailbox, newest first. */
export class ListMockEmailsUseCase {
  constructor(private readonly repository: MailboxRepository) {}

  execute(
    request: { limit?: number } = {},
  ): Observable<Either<FailureEntity, readonly MockEmailEntity[]>> {
    return this.repository.listEmails(request.limit);
  }
}
