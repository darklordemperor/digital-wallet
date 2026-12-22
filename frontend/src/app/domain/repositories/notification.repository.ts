import { Observable } from 'rxjs';
import { Either } from '../shared/either';
import { FailureEntity } from '../shared/failure.entity';
import { NotificationEntity } from '../entities/notification/notification.entity';

/** The notification inbox. Bound to `NotificationRepositoryImpl`. */
export abstract class NotificationRepository {
  abstract list(limit?: number): Observable<Either<FailureEntity, readonly NotificationEntity[]>>;

  abstract unreadCount(): Observable<Either<FailureEntity, { readonly unread: number }>>;

  abstract markRead(id: string): Observable<Either<FailureEntity, void>>;

  abstract markAllRead(): Observable<Either<FailureEntity, { readonly updated: number }>>;
}
