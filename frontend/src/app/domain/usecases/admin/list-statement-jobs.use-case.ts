import { Observable } from 'rxjs';
import { StatementJobRunEntity } from '../../entities/admin/admin.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Latest run of the monthly statement job per month. */
export class ListStatementJobsUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(): Observable<Either<FailureEntity, readonly StatementJobRunEntity[]>> {
    return this.repository.statementJobs();
  }
}
