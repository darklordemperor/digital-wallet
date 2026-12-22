import { Observable } from 'rxjs';
import { NotificationRepository } from '../../repositories/notification.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Marks every notification as read. */
export class MarkAllNotificationsReadUseCase {
  constructor(private readonly repository: NotificationRepository) {}

  execute(): Observable<Either<FailureEntity, { readonly updated: number }>> {
    return this.repository.markAllRead();
  }
}
