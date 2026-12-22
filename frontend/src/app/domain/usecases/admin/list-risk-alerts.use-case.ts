import { Observable } from 'rxjs';
import { RiskAlertEntity, RiskAlertQuery } from '../../entities/admin/admin.entity';
import { PageEntity } from '../../shared/page.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Risk and fraud alerts, filterable by status. */
export class ListRiskAlertsUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(
    request: { query?: RiskAlertQuery } = {},
  ): Observable<Either<FailureEntity, PageEntity<RiskAlertEntity>>> {
    return this.repository.listRiskAlerts(request.query);
  }
}
