import { MockEmail } from '../../core/models/wallet.models';
import { MockEmailEntity } from '../../domain/entities/mailbox/mock-email.entity';

export function toMockEmailEntity(dto: MockEmail): MockEmailEntity {
  return { id: dto.id, to: dto.to, subject: dto.subject, body: dto.body, sentAt: dto.sentAt };
}
