import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Either } from '../../domain/shared/either';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { NotificationApiService } from '../../core/api/notification-api.service';
import { NotificationEntity } from '../../domain/entities/notification/notification.entity';
import { NotificationRepository } from '../../domain/repositories/notification.repository';
import { toNotificationEntity } from './notification.repository.mapper';
import { toEither, toVoid, withoutTrailingUndefined } from './to-either';

/** `NotificationRepository` over the REST API. */
@Injectable()
export class NotificationRepositoryImpl extends NotificationRepository {
  private readonly api = inject(NotificationApiService);

  list(limit?: number): Observable<Either<FailureEntity, readonly NotificationEntity[]>> {
    return this.api
      .list(...withoutTrailingUndefined(limit))
      .pipe(toEither((list) => list.map(toNotificationEntity)));
  }

  unreadCount(): Observable<Either<FailureEntity, { readonly unread: number }>> {
    return this.api.unreadCount().pipe(toEither((res) => ({ unread: res.unread })));
  }

  markRead(id: string): Observable<Either<FailureEntity, void>> {
    return this.api.markRead(id).pipe(toEither(toVoid));
  }

  markAllRead(): Observable<Either<FailureEntity, { readonly updated: number }>> {
    return this.api.markAllRead().pipe(toEither((res) => ({ updated: res.updated })));
  }
}
