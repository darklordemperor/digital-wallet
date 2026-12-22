/** How a transfer is addressed. EMAIL is legacy (kept for old receipts and favorites). */
export type RecipientType = 'EMAIL' | 'PROMPTPAY_PHONE' | 'BANK_ACCOUNT';
/** Addresses a user can link or send to today. */
export type AliasType = Exclude<RecipientType, 'EMAIL'>;

export interface BankEntity {
  readonly code: string;
  readonly shortName: string;
  readonly nameTh: string;
  readonly nameEn: string;
  readonly color: string;
  /** Valid account number lengths (most banks 10, some 12 or 15). */
  readonly accountLengths: readonly number[];
}

/** A recipient address entered by the user. `bankCode` only for BANK_ACCOUNT. */
export interface RecipientInput {
  readonly type: AliasType;
  readonly bankCode?: string | null;
  readonly value: string;
}

/** Who the money will reach, with name and number masked for privacy. */
export interface RecipientPreviewEntity {
  readonly type: AliasType;
  readonly bankCode: string | null;
  readonly maskedValue: string;
  readonly maskedName: string;
  readonly avatarUrl?: string | null;
}

export interface SavedRecipientEntity {
  readonly id: string;
  readonly nickname: string;
  readonly type: AliasType;
  readonly bankCode: string | null;
  readonly value: string;
  /** Masked label for lists, e.g. "SCB xxx-x-x2222-x". */
  readonly display: string;
  readonly createdAt: string;
}

/** An account or phone number the signed-in user receives money on. */
export interface PaymentAliasEntity {
  readonly id: string;
  readonly type: AliasType;
  readonly bankCode: string | null;
  readonly value: string;
  readonly display: string;
  readonly createdAt: string;
}
