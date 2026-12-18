import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, shareReplay } from 'rxjs';
import {
  Bank,
  PaymentAlias,
  RecipientInput,
  RecipientPreview,
  SavedRecipient,
} from '../models/wallet.models';

@Injectable({ providedIn: 'root' })
export class RecipientApiService {
  private readonly http = inject(HttpClient);

  /** The bank list rarely changes: fetched once per app session and shared. */
  private banks$: Observable<Bank[]> | null = null;

  banks(): Observable<Bank[]> {
    this.banks$ ??= this.http.get<Bank[]>('/api/v1/banks').pipe(shareReplay(1));
    return this.banks$;
  }

  lookup(recipient: RecipientInput): Observable<RecipientPreview> {
    return this.http.post<RecipientPreview>('/api/v1/recipients/lookup', clean(recipient));
  }

  listSaved(): Observable<SavedRecipient[]> {
    return this.http.get<SavedRecipient[]>('/api/v1/recipients/saved');
  }

  save(recipient: RecipientInput, nickname: string): Observable<SavedRecipient> {
    return this.http.post<SavedRecipient>('/api/v1/recipients/saved', {
      recipient: clean(recipient),
      nickname: nickname.trim(),
    });
  }

  deleteSaved(id: string): Observable<void> {
    return this.http.delete<void>(`/api/v1/recipients/saved/${encodeURIComponent(id)}`);
  }

  listAliases(): Observable<PaymentAlias[]> {
    return this.http.get<PaymentAlias[]>('/api/v1/me/aliases');
  }

  linkAlias(recipient: RecipientInput): Observable<PaymentAlias> {
    return this.http.post<PaymentAlias>('/api/v1/me/aliases', clean(recipient));
  }

  unlinkAlias(id: string): Observable<void> {
    return this.http.delete<void>(`/api/v1/me/aliases/${encodeURIComponent(id)}`);
  }
}

/** Icon path for a bank code, or the PromptPay badge. Files live in public/banks and may be replaced. */
export function recipientIcon(type: string, bankCode: string | null | undefined): string {
  if (type === 'BANK_ACCOUNT') {
    return bankCode ? `/banks/${bankCode}.png` : '/banks/bank.svg';
  }
  return '/banks/promptpay.png';
}

function clean(recipient: RecipientInput): RecipientInput {
  return recipient.type === 'BANK_ACCOUNT'
    ? { type: recipient.type, bankCode: recipient.bankCode, value: recipient.value.trim() }
    : { type: recipient.type, value: recipient.value.trim() };
}
