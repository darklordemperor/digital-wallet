import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  DailySummaryResponse,
  TopupResponse,
  TransactionEntryType,
  TransactionPage,
  TransferResponse,
  WalletSummary,
} from '../models/wallet.models';

export interface TransactionQuery {
  from?: string;
  to?: string;
  type?: TransactionEntryType | '';
  page?: number;
  size?: number;
}

@Injectable({ providedIn: 'root' })
export class WalletApiService {
  private readonly http = inject(HttpClient);

  getMyWallet(): Observable<WalletSummary> {
    return this.http.get<WalletSummary>('/api/v1/wallets/me');
  }

  topup(amount: number, idempotencyKey: string): Observable<TopupResponse> {
    const headers = new HttpHeaders({ 'Idempotency-Key': idempotencyKey });
    return this.http.post<TopupResponse>('/api/v1/topups', { amount }, { headers });
  }

  transfer(
    recipientEmail: string,
    amount: number,
    note: string | null,
    idempotencyKey: string,
  ): Observable<TransferResponse> {
    const headers = new HttpHeaders({ 'Idempotency-Key': idempotencyKey });
    return this.http.post<TransferResponse>(
      '/api/v1/transfers',
      { recipientEmail, amount, note: note && note.trim() ? note.trim() : null },
      { headers },
    );
  }

  getTransactions(query: TransactionQuery = {}): Observable<TransactionPage> {
    const params = this.filterParams(query)
      .set('page', String(query.page ?? 0))
      .set('size', String(query.size ?? 20));
    return this.http.get<TransactionPage>('/api/v1/transactions', { params });
  }

  /** Downloads all transactions matching the filters (paging is ignored) as a CSV blob. */
  exportTransactionsCsv(query: Omit<TransactionQuery, 'page' | 'size'> = {}): Observable<Blob> {
    return this.http.get('/api/v1/transactions/export.csv', {
      params: this.filterParams(query),
      responseType: 'blob',
    });
  }

  private filterParams(query: TransactionQuery): HttpParams {
    let params = new HttpParams();
    if (query.from) {
      params = params.set('from', query.from);
    }
    if (query.to) {
      params = params.set('to', query.to);
    }
    if (query.type) {
      params = params.set('type', query.type);
    }
    return params;
  }

  getDailySummary(days = 7): Observable<DailySummaryResponse> {
    const params = new HttpParams().set('days', String(days));
    return this.http.get<DailySummaryResponse>('/api/v1/summaries/daily', { params });
  }

  generateIdempotencyKey(prefix: string): string {
    const uuid =
      typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
        ? crypto.randomUUID()
        : `${Date.now()}-${Math.random().toString(36).slice(2, 11)}`;
    return `${prefix}-${uuid}`;
  }
}
