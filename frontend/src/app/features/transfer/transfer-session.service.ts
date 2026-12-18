import { Injectable } from '@angular/core';
import { RecipientPreview, TransferOtpRequest } from '../../core/models/wallet.models';
import { RecipientDraft } from '../../shared/recipient/recipient-draft';

export interface PendingTransfer {
  recipient: RecipientDraft;
  amount: number;
  note: string;
  preview: RecipientPreview;
  otpInfo: TransferOtpRequest | null;
  otpRequired: boolean;
  idempotencyKey: string;
  saveRecipient: boolean;
  nickname: string;
}

/**
 * Keeps an in-progress transfer confirmation alive across route switches (e.g. opening the Mock
 * Mailbox to read an OTP and returning to /transfer). Cleared on completion, edit, or logout.
 */
const PENDING_TTL_MS = 5 * 60 * 1000;

@Injectable({ providedIn: 'root' })
export class TransferSessionService {
  private pending: PendingTransfer | null = null;
  private savedAt = 0;

  save(state: PendingTransfer): void {
    this.pending = {
      ...state,
      recipient: { ...state.recipient },
    };
    this.savedAt = Date.now();
  }

  get(): PendingTransfer | null {
    if (!this.pending) {
      return null;
    }
    if (Date.now() - this.savedAt > PENDING_TTL_MS) {
      this.pending = null;
      return null;
    }
    return this.pending;
  }

  clear(): void {
    this.pending = null;
    this.savedAt = 0;
  }
}
