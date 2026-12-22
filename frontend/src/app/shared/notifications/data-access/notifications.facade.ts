import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { NotificationEntity } from '../../../domain/entities/notification/notification.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { CountUnreadNotificationsUseCase } from '../../../domain/usecases/notification/count-unread-notifications.use-case';
import { ListNotificationsUseCase } from '../../../domain/usecases/notification/list-notifications.use-case';
import { MarkAllNotificationsReadUseCase } from '../../../domain/usecases/notification/mark-all-notifications-read.use-case';
import { MarkNotificationReadUseCase } from '../../../domain/usecases/notification/mark-notification-read.use-case';

/** Adapter of the notification bell (live pushes come from `NotificationStreamService`). */
@Injectable({ providedIn: 'root' })
export class NotificationsFacade {
  private readonly listNotifications = inject(ListNotificationsUseCase);
  private readonly countUnread = inject(CountUnreadNotificationsUseCase);
  private readonly markNotificationRead = inject(MarkNotificationReadUseCase);
  private readonly markAllNotificationsRead = inject(MarkAllNotificationsReadUseCase);

  list(limit?: number): Observable<readonly NotificationEntity[]> {
    return this.listNotifications.execute({ limit }).pipe(foldOrThrow());
  }

  unreadCount(): Observable<{ readonly unread: number }> {
    return this.countUnread.execute().pipe(foldOrThrow());
  }

  markRead(id: string): Observable<void> {
    return this.markNotificationRead.execute({ id }).pipe(foldOrThrow());
  }

  markAllRead(): Observable<{ readonly updated: number }> {
    return this.markAllNotificationsRead.execute().pipe(foldOrThrow());
  }
}
