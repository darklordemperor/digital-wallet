import { Observable } from 'rxjs';
import { Either } from '../shared/either';
import { FailureEntity } from '../shared/failure.entity';
import {
  CreateScheduledTransferRequest,
  ScheduledTransferEntity,
} from '../entities/scheduled/scheduled-transfer.entity';

/** Scheduled and recurring transfers. Bound to `ScheduledTransferRepositoryImpl`. */
export abstract class ScheduledTransferRepository {
  abstract list(): Observable<Either<FailureEntity, readonly ScheduledTransferEntity[]>>;

  abstract create(
    request: CreateScheduledTransferRequest,
  ): Observable<Either<FailureEntity, ScheduledTransferEntity>>;

  abstract pause(id: string): Observable<Either<FailureEntity, ScheduledTransferEntity>>;

  abstract resume(id: string): Observable<Either<FailureEntity, ScheduledTransferEntity>>;

  abstract cancel(id: string): Observable<Either<FailureEntity, ScheduledTransferEntity>>;
}
