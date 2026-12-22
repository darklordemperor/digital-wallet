import { Observable } from 'rxjs';
import { NotificationRepository } from '../../repositories/notification.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** Marks one notification as read. */
export class MarkNotificationReadUseCase {
  constructor(private readonly repository: NotificationRepository) {}

  execute(request: { id: string }): Observable<Either<FailureEntity, void>> {
    return this.repository.markRead(request.id);
  }
}
