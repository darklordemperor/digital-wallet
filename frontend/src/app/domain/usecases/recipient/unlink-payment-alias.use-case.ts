import { Observable } from 'rxjs';
import { RecipientRepository } from '../../repositories/recipient.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Removes a linked account or phone number. */
export class UnlinkPaymentAliasUseCase {
  constructor(private readonly repository: RecipientRepository) {}

  execute(request: { id: string }): Observable<Either<FailureEntity, void>> {
    return this.repository.unlinkAlias(request.id);
  }
}
