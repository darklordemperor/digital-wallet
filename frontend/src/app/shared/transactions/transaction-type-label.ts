import { TransactionType } from '../../domain/entities/wallet/transaction.entity';

/** The name of a transaction type as the user reads it. */
export function transactionTypeLabel(type: TransactionType): string {
  switch (type) {
    case 'TOPUP':
      return $localize`:@@tx.type.topup:Top Up`;
    case 'TRANSFER_IN':
      return $localize`:@@tx.type.received:Received`;
    case 'TRANSFER_OUT':
      return $localize`:@@tx.type.sent:Sent`;
    case 'REVERSAL_IN':
      return $localize`:@@tx.type.refund:Refund`;
    case 'REVERSAL_OUT':
      return $localize`:@@tx.type.reversed:Reversed`;
    case 'BANK_OUT':
      return $localize`:@@tx.type.bank-out:To another bank`;
    case 'BANK_REFUND':
      return $localize`:@@tx.type.bank-refund:Returned by the other bank`;
  }
}
