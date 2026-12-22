import { AppNotification } from '../../core/models/wallet.models';
import { NotificationEntity } from '../../domain/entities/notification/notification.entity';

export function toNotificationEntity(dto: AppNotification): NotificationEntity {
  return {
    id: dto.id,
    type: dto.type,
    title: dto.title,
    body: dto.body,
    referenceId: dto.referenceId,
    read: dto.read,
    createdAt: dto.createdAt,
  };
}
