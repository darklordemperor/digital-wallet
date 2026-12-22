import { Observable } from 'rxjs';
import { PaymentAliasEntity, RecipientInput } from '../../entities/recipient/recipient.entity';
import { RecipientRepository } from '../../repositories/recipient.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Links an account or phone number to receive money on. */
export class LinkPaymentAliasUseCase {
  constructor(private readonly repository: RecipientRepository) {}

  execute(request: {
    recipient: RecipientInput;
  }): Observable<Either<FailureEntity, PaymentAliasEntity>> {
    return this.repository.linkAlias(request.recipient);
  }
}
