import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { BankEntity } from '../../../domain/entities/recipient/recipient.entity';
import {
  CreateScheduledTransferRequest,
  ScheduledTransferEntity,
} from '../../../domain/entities/scheduled/scheduled-transfer.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { ListBanksUseCase } from '../../../domain/usecases/recipient/list-banks.use-case';
import { CancelScheduledTransferUseCase } from '../../../domain/usecases/scheduled-transfer/cancel-scheduled-transfer.use-case';
import { CreateScheduledTransferUseCase } from '../../../domain/usecases/scheduled-transfer/create-scheduled-transfer.use-case';
import { ListScheduledTransfersUseCase } from '../../../domain/usecases/scheduled-transfer/list-scheduled-transfers.use-case';
import { PauseScheduledTransferUseCase } from '../../../domain/usecases/scheduled-transfer/pause-scheduled-transfer.use-case';
import { ResumeScheduledTransferUseCase } from '../../../domain/usecases/scheduled-transfer/resume-scheduled-transfer.use-case';

/** Adapter of the scheduled transfers panel: use cases in, unwrapped values (or a FailureEntity) out. */
@Injectable({ providedIn: 'root' })
export class ScheduledTransfersFacade {
  private readonly listSchedules = inject(ListScheduledTransfersUseCase);
  private readonly createSchedule = inject(CreateScheduledTransferUseCase);
  private readonly pauseSchedule = inject(PauseScheduledTransferUseCase);
  private readonly resumeSchedule = inject(ResumeScheduledTransferUseCase);
  private readonly cancelSchedule = inject(CancelScheduledTransferUseCase);
  private readonly listBanks = inject(ListBanksUseCase);

  list(): Observable<readonly ScheduledTransferEntity[]> {
    return this.listSchedules.execute().pipe(foldOrThrow());
  }

  create(request: CreateScheduledTransferRequest): Observable<ScheduledTransferEntity> {
    return this.createSchedule.execute({ schedule: request }).pipe(foldOrThrow());
  }

  pause(id: string): Observable<ScheduledTransferEntity> {
    return this.pauseSchedule.execute({ id }).pipe(foldOrThrow());
  }

  resume(id: string): Observable<ScheduledTransferEntity> {
    return this.resumeSchedule.execute({ id }).pipe(foldOrThrow());
  }

  cancel(id: string): Observable<ScheduledTransferEntity> {
    return this.cancelSchedule.execute({ id }).pipe(foldOrThrow());
  }

  banks(): Observable<readonly BankEntity[]> {
    return this.listBanks.execute().pipe(foldOrThrow());
  }
}
