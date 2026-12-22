import { Observable } from 'rxjs';
import { RiskAlertEntity } from '../../entities/admin/admin.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Freezes the alert's wallet and marks the alert actioned. */
export class FreezeFromRiskAlertUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(request: { alertId: string }): Observable<Either<FailureEntity, RiskAlertEntity>> {
    return this.repository.freezeFromRiskAlert(request.alertId);
  }
}
