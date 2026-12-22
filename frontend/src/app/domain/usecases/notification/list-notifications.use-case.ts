import { Observable } from 'rxjs';
import { NotificationEntity } from '../../entities/notification/notification.entity';
import { NotificationRepository } from '../../repositories/notification.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** The notification inbox, newest first. */
export class ListNotificationsUseCase {
  constructor(private readonly repository: NotificationRepository) {}

  execute(
    request: { limit?: number } = {},
  ): Observable<Either<FailureEntity, readonly NotificationEntity[]>> {
    return this.repository.list(request.limit);
  }
}
