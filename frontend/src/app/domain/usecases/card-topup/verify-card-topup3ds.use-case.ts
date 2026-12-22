import { Observable } from 'rxjs';
import { CardTopupIntentEntity } from '../../entities/card/card-topup.entity';
import { CardTopupRepository } from '../../repositories/card-topup.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Confirms the 3-D Secure code; the top-up is then settled by the signed webhook. */
export class VerifyCardTopup3dsUseCase {
  constructor(private readonly repository: CardTopupRepository) {}

  execute(request: {
    intentId: string;
    otp: string;
    simulateDecline?: boolean;
  }): Observable<Either<FailureEntity, CardTopupIntentEntity>> {
    return this.repository.verify3ds(request.intentId, request.otp, request.simulateDecline);
  }
}
