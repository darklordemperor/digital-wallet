import { Observable } from 'rxjs';
import { PaymentAliasEntity } from '../../entities/recipient/recipient.entity';
import { RecipientRepository } from '../../repositories/recipient.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Accounts and phone numbers the user receives money on. */
export class ListPaymentAliasesUseCase {
  constructor(private readonly repository: RecipientRepository) {}

  execute(): Observable<Either<FailureEntity, readonly PaymentAliasEntity[]>> {
    return this.repository.listAliases();
  }
}
