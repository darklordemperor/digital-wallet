import { Observable } from 'rxjs';
import { ScheduledTransferEntity } from '../../entities/scheduled/scheduled-transfer.entity';
import { ScheduledTransferRepository } from '../../repositories/scheduled-transfer.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Pauses a schedule. */
export class PauseScheduledTransferUseCase {
  constructor(private readonly repository: ScheduledTransferRepository) {}

  execute(request: { id: string }): Observable<Either<FailureEntity, ScheduledTransferEntity>> {
    return this.repository.pause(request.id);
  }
}
