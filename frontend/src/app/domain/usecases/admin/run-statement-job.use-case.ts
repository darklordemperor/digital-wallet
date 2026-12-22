import { Observable } from 'rxjs';
import { StatementJobRunEntity } from '../../entities/admin/admin.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Runs (or retries) the statement job for a month. */
export class RunStatementJobUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(request: { month: string }): Observable<Either<FailureEntity, StatementJobRunEntity>> {
    return this.repository.runStatementJob(request.month);
  }
}
