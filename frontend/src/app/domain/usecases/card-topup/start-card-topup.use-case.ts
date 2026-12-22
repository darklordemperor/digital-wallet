import { Observable } from 'rxjs';
import {
  CardTopupIntentEntity,
  StartCardTopupRequest,
} from '../../entities/card/card-topup.entity';
import { CardTopupRepository } from '../../repositories/card-topup.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Creates a card top-up that waits for the 3-D Secure code. */
export class StartCardTopupUseCase {
  constructor(private readonly repository: CardTopupRepository) {}

  execute(request: {
    card: StartCardTopupRequest;
    idempotencyKey: string;
  }): Observable<Either<FailureEntity, CardTopupIntentEntity>> {
    return this.repository.startTopup(request.card, request.idempotencyKey);
  }
}
