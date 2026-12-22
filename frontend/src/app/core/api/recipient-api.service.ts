import { HttpClient, HttpParams } from '@angular/common/http';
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

  /** Autocomplete over the caller's own saved recipients (never a system-wide lookup). */
  searchSaved(query: string, bankCode: string, limit = 8): Observable<SavedRecipient[]> {
    let params = new HttpParams().set('q', query).set('limit', String(limit));
    if (bankCode) {
      params = params.set('bankCode', bankCode);
    }
    return this.http.get<SavedRecipient[]>('/api/v1/recipients/saved', { params });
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

function clean(recipient: RecipientInput): RecipientInput {
  return recipient.type === 'BANK_ACCOUNT'
    ? { type: recipient.type, bankCode: recipient.bankCode, value: recipient.value.trim() }
    : { type: recipient.type, value: recipient.value.trim() };
}
