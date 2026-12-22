import { Observable } from 'rxjs';
import { BankEntity } from '../../entities/recipient/recipient.entity';
import { RecipientRepository } from '../../repositories/recipient.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Thai banks with their account number lengths. */
export class ListBanksUseCase {
  constructor(private readonly repository: RecipientRepository) {}

  execute(): Observable<Either<FailureEntity, readonly BankEntity[]>> {
    return this.repository.banks();
  }
}
