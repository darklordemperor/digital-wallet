import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SavedRecipientEntity } from '../../../domain/entities/recipient/recipient.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { SearchSavedRecipientsUseCase } from '../../../domain/usecases/recipient/search-saved-recipients.use-case';

/** Adapter for the recipient autocomplete: searches the caller's own saved recipients only. */
@Injectable({ providedIn: 'root' })
export class SavedRecipientsFacade {
  private readonly searchSavedRecipients = inject(SearchSavedRecipientsUseCase);

  searchSaved(
    query: string,
    bankCode: string,
    limit?: number,
  ): Observable<readonly SavedRecipientEntity[]> {
    return this.searchSavedRecipients.execute({ query, bankCode, limit }).pipe(foldOrThrow());
  }
}
