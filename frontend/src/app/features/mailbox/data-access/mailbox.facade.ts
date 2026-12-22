import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { MockEmailEntity } from '../../../domain/entities/mailbox/mock-email.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { ListMockEmailsUseCase } from '../../../domain/usecases/mailbox/list-mock-emails.use-case';

/** Adapter of the simulated mailbox (nothing is really sent): OTP and 3-D Secure emails. */
@Injectable({ providedIn: 'root' })
export class MailboxFacade {
  private readonly listMockEmails = inject(ListMockEmailsUseCase);

  mockMailbox(limit?: number): Observable<readonly MockEmailEntity[]> {
    return this.listMockEmails.execute({ limit }).pipe(foldOrThrow());
  }
}
