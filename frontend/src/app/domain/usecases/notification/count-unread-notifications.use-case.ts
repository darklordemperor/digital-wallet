import { Observable } from 'rxjs';
import { NotificationRepository } from '../../repositories/notification.repository';
import { Either } from '../../shared/either';
import { FailureEntity } from '../../shared/failure.entity';

/** How many notifications are unread (bell badge). */
export class CountUnreadNotificationsUseCase {
  constructor(private readonly repository: NotificationRepository) {}

  execute(): Observable<Either<FailureEntity, { readonly unread: number }>> {
    return this.repository.unreadCount();
  }
}
