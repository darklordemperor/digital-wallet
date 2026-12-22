import { Observable } from 'rxjs';
import { ReversalResultEntity } from '../../entities/admin/admin.entity';
import { AdminRepository } from '../../repositories/admin.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Compensates a completed transfer with a reversal (never rewrites it). */
export class ReverseTransferUseCase {
  constructor(private readonly repository: AdminRepository) {}

  execute(request: {
    transferId: string;
    reason: string;
    idempotencyKey: string;
  }): Observable<Either<FailureEntity, ReversalResultEntity>> {
    return this.repository.reverseTransfer(
      request.transferId,
      request.reason,
      request.idempotencyKey,
    );
  }
}
