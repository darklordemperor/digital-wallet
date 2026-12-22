import { Observable } from 'rxjs';
import { ScheduledTransferEntity } from '../../entities/scheduled/scheduled-transfer.entity';
import { ScheduledTransferRepository } from '../../repositories/scheduled-transfer.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** The user's scheduled and recurring transfers. */
export class ListScheduledTransfersUseCase {
  constructor(private readonly repository: ScheduledTransferRepository) {}

  execute(): Observable<Either<FailureEntity, readonly ScheduledTransferEntity[]>> {
    return this.repository.list();
  }
}
