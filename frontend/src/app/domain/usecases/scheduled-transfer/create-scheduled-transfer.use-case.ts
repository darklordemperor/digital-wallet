import { Observable } from 'rxjs';
import {
  CreateScheduledTransferRequest,
  ScheduledTransferEntity,
} from '../../entities/scheduled/scheduled-transfer.entity';
import { ScheduledTransferRepository } from '../../repositories/scheduled-transfer.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Schedules a one-off or recurring transfer. */
export class CreateScheduledTransferUseCase {
  constructor(private readonly repository: ScheduledTransferRepository) {}

  execute(request: {
    schedule: CreateScheduledTransferRequest;
  }): Observable<Either<FailureEntity, ScheduledTransferEntity>> {
    return this.repository.create(request.schedule);
  }
}
