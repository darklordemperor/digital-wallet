/** Money on its way to another bank. PENDING until that bank has given a final answer. */
export interface BankTransferEntity {
  readonly id: string;
  readonly accountDisplay: string;
  readonly amount: number;
  readonly note: string | null;
  readonly status: 'PENDING' | 'COMPLETED' | 'REFUNDED';
  readonly failureReason: string | null;
  readonly createdAt: string;
}

export interface CreateBankTransferRequest {
  readonly accountNumber: string;
  readonly amount: number;
  readonly note: string | null;
  readonly otp?: string;
  readonly otpChallengeId?: string | null;
}
