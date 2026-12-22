import { ScheduledTransfer } from '../../core/models/wallet.models';
import { ScheduledTransferEntity } from '../../domain/entities/scheduled/scheduled-transfer.entity';

export function toScheduledTransferEntity(dto: ScheduledTransfer): ScheduledTransferEntity {
  return {
    id: dto.id,
    recipientEmail: dto.recipientEmail,
    recipientType: dto.recipientType,
    recipientBankCode: dto.recipientBankCode,
    recipientDisplay: dto.recipientDisplay,
    amount: dto.amount,
    note: dto.note,
    frequency: dto.frequency,
    startAt: dto.startAt,
    nextRunAt: dto.nextRunAt,
    status: dto.status,
    runCount: dto.runCount,
    lastRunAt: dto.lastRunAt,
    lastErrorCode: dto.lastErrorCode,
    createdAt: dto.createdAt,
  };
}
