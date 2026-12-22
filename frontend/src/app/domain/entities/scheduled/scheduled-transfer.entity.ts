import { RecipientInput, RecipientType } from '../recipient/recipient.entity';

export type ScheduleFrequency = 'ONCE' | 'DAILY' | 'WEEKLY' | 'MONTHLY';
export type ScheduleStatus = 'ACTIVE' | 'PAUSED' | 'CANCELLED' | 'COMPLETED' | 'FAILED';

export interface ScheduledTransferEntity {
  readonly id: string;
  readonly recipientEmail: string | null;
  readonly recipientType: RecipientType;
  readonly recipientBankCode: string | null;
  readonly recipientDisplay: string;
  readonly amount: number;
  readonly note: string | null;
  readonly frequency: ScheduleFrequency;
  readonly startAt: string;
  readonly nextRunAt: string | null;
  readonly status: ScheduleStatus;
  readonly runCount: number;
  readonly lastRunAt: string | null;
  readonly lastErrorCode: string | null;
  readonly createdAt: string;
}

export interface CreateScheduledTransferRequest {
  readonly recipient: RecipientInput;
  readonly amount: number;
  readonly note: string | null;
  readonly frequency: ScheduleFrequency;
  /** ISO-8601 instant of the first run. */
  readonly startAt: string;
  /** Needed for large amounts when 2FA is on. */
  readonly otp?: string;
}
