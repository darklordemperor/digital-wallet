import { Observable } from 'rxjs';
import { AuditLogEntity, AuditLogQuery } from '../../entities/admin/admin.entity';
import { PageEntity } from '../../shared/page.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** The audit trail, newest first. */
export class ListAuditLogsUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(
    request: { query?: AuditLogQuery } = {},
  ): Observable<Either<FailureEntity, PageEntity<AuditLogEntity>>> {
    return this.repository.listAuditLogs(request.query);
  }
}
