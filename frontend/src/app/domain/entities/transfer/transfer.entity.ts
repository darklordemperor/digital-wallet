import { RecipientType } from '../recipient/recipient.entity';

/** How the user proves a transfer: EMAIL code (mock mailbox), TOTP app, or NONE needed. */
export interface TransferOtpEntity {
  readonly method: 'EMAIL' | 'TOTP' | 'NONE';
  readonly challengeId: string | null;
  readonly maskedEmail: string | null;
  readonly reference: string | null;
  /** Seconds until the code expires. */
  readonly expiresIn: number;
}

export interface TransferResultEntity {
  readonly transferId: string;
  readonly fromWalletId: string;
  readonly toWalletId: string;
  /** Only set when the transfer was addressed by email. */
  readonly recipientEmail: string | null;
  readonly recipientName: string;
  /** Masked alias the sender used; null for email. */
  readonly recipientDisplay: string | null;
  readonly amount: number;
  readonly balanceAfter: number;
  readonly note: string | null;
  readonly status: string;
  readonly createdAt: string;
}

export interface TransferReceiptEntity {
  readonly transferId: string;
  readonly reference: string;
  readonly status: 'COMPLETED' | 'REVERSED';
  /** The receipt reads differently for the sender and the recipient. */
  readonly viewerRole: 'SENDER' | 'RECIPIENT';
  readonly amount: number;
  readonly fee: number;
  readonly note: string | null;
  readonly createdAt: string;
  readonly senderName: string;
  readonly recipientName: string;
  readonly recipientDisplay: string;
  readonly recipientType: RecipientType;
  readonly recipientBankCode: string | null;
  /** Only for the sender. */
  readonly balanceAfter: number | null;
}

/** A past transfer saved as a one-tap shortcut (a code is still required to send it again). */
export interface FavoriteTransferEntity {
  readonly id: string;
  readonly nickname: string;
  readonly recipientType: RecipientType;
  readonly bankCode: string | null;
  readonly recipientValue: string;
  readonly recipientDisplay: string;
  readonly recipientName: string;
  readonly amount: number;
  readonly note: string | null;
  readonly createdAt: string;
}
