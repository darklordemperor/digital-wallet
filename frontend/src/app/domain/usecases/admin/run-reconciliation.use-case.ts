import { Observable } from 'rxjs';
import { ReconciliationReportEntity } from '../../entities/admin/admin.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Checks every wallet against its ledger and the double-entry invariants. */
export class RunReconciliationUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(): Observable<Either<FailureEntity, ReconciliationReportEntity>> {
    return this.repository.runReconciliation();
  }
}
