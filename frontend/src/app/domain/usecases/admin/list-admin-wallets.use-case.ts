import { Observable } from 'rxjs';
import { AdminWalletEntity, AdminWalletQuery } from '../../entities/admin/admin.entity';
import { PageEntity } from '../../shared/page.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Wallets with their owners, searchable by email and status. */
export class ListAdminWalletsUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(
    request: { query?: AdminWalletQuery } = {},
  ): Observable<Either<FailureEntity, PageEntity<AdminWalletEntity>>> {
    return this.repository.listWallets(request.query);
  }
}
