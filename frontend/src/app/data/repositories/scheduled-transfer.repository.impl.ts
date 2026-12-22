import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Either } from '../../domain/shared/either';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { ScheduledTransferApiService } from '../../core/api/scheduled-transfer-api.service';
import {
  CreateScheduledTransferRequest,
  ScheduledTransferEntity,
} from '../../domain/entities/scheduled/scheduled-transfer.entity';
import { ScheduledTransferRepository } from '../../domain/repositories/scheduled-transfer.repository';
import { toScheduledTransferEntity } from './scheduled-transfer.repository.mapper';
import { toEither } from './to-either';

/** `ScheduledTransferRepository` over the REST API. */
@Injectable()
export class ScheduledTransferRepositoryImpl extends ScheduledTransferRepository {
  private readonly api = inject(ScheduledTransferApiService);

  list(): Observable<Either<FailureEntity, readonly ScheduledTransferEntity[]>> {
    return this.api.list().pipe(toEither((list) => list.map(toScheduledTransferEntity)));
  }

  create(
    request: CreateScheduledTransferRequest,
  ): Observable<Either<FailureEntity, ScheduledTransferEntity>> {
    return this.api.create(request).pipe(toEither(toScheduledTransferEntity));
  }

  pause(id: string): Observable<Either<FailureEntity, ScheduledTransferEntity>> {
    return this.api.pause(id).pipe(toEither(toScheduledTransferEntity));
  }

  resume(id: string): Observable<Either<FailureEntity, ScheduledTransferEntity>> {
    return this.api.resume(id).pipe(toEither(toScheduledTransferEntity));
  }

  cancel(id: string): Observable<Either<FailureEntity, ScheduledTransferEntity>> {
    return this.api.cancel(id).pipe(toEither(toScheduledTransferEntity));
  }
}
