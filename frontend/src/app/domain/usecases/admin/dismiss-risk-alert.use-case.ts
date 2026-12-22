import { Observable } from 'rxjs';
import { RiskAlertEntity } from '../../entities/admin/admin.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Closes an alert without action. */
export class DismissRiskAlertUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(request: { alertId: string }): Observable<Either<FailureEntity, RiskAlertEntity>> {
    return this.repository.dismissRiskAlert(request.alertId);
  }
}
