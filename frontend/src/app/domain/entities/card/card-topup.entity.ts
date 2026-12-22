/** A tokenised card kept for later top-ups (only the CVV is asked again). */
export interface SavedCardEntity {
  readonly id: string;
  readonly userId: string;
  readonly cardToken: string;
  readonly brand: string;
  readonly last4: string;
  readonly expMonth: number;
  readonly expYear: number;
  readonly holderName: string;
  readonly nickname: string | null;
  readonly createdAt: string;
}

export type CardTopupStatus = 'PENDING_3DS' | 'SUCCEEDED' | 'FAILED' | 'EXPIRED';

/** A card top-up in progress: waits for the 3-D Secure code, then is settled by the signed webhook. */
export interface CardTopupIntentEntity {
  readonly intentId: string;
  readonly status: CardTopupStatus;
  readonly amount: number;
  readonly cardBrand: string;
  readonly cardLast4: string;
  readonly expMonth: number;
  readonly expYear: number;
  readonly holderName: string;
  readonly otpReference: string;
  readonly maskedEmail: string;
  readonly expiresAt: string;
  readonly providerEventId: string | null;
  readonly failureReason: string | null;
  readonly topupId: string | null;
  readonly balanceAfter: number | null;
}

/** Either a saved card (`savedCardId` + `cvv`) or a new card's details. */
export interface StartCardTopupRequest {
  readonly savedCardId?: string | null;
  readonly cardNumber?: string;
  readonly expMonth?: number;
  readonly expYear?: number;
  readonly cvv: string;
  readonly holderName?: string;
  readonly amount: number;
  readonly saveCard?: boolean;
  readonly nickname?: string;
}
