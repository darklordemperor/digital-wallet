/** Icon path for a bank code, or the PromptPay badge. Files live in public/banks and may be replaced. */
export function recipientIcon(type: string, bankCode: string | null | undefined): string {
  if (type === 'BANK_ACCOUNT') {
    return bankCode ? `/banks/${bankCode}.png` : '/banks/bank.svg';
  }
  return '/banks/promptpay.png';
}
