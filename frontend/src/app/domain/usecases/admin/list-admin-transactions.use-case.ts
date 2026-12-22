import { Observable } from 'rxjs';
import { AdminTransactionEntity, AdminTransactionQuery } from '../../entities/admin/admin.entity';
import { PageEntity } from '../../shared/page.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Every customer's ledger entries. */
export class ListAdminTransactionsUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(
    request: { query?: AdminTransactionQuery } = {},
  ): Observable<Either<FailureEntity, PageEntity<AdminTransactionEntity>>> {
    return this.repository.listTransactions(request.query);
  }
}
