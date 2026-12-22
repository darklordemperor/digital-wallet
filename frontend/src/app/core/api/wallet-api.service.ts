import { HttpClient, HttpHeaders, HttpParams, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CardTopupIntentView,
  DailyLimit,
  DailySummaryResponse,
  FavoriteTransfer,
  TransferReceipt,
  MockEmail,
  TransferOtpRequest,
  RecipientInput,
  SavedCard,
  TopupResponse,
  TransactionEntryType,
  TransactionFeed,
  TransactionPage,
  TransferResponse,
  WalletSummary,
} from '../models/wallet.models';
import { REQUEST_TIMEOUT_MS } from '../errors/resilience.interceptor';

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
    recipient: RecipientInput,
    amount: number,
    note: string | null,
    idempotencyKey: string,
    otp?: string,
    otpChallengeId?: string | null,
  ): Observable<TransferResponse> {
    const headers = new HttpHeaders({ 'Idempotency-Key': idempotencyKey });
    const body: Record<string, unknown> = {
      recipient,
      amount,
      note: note && note.trim() ? note.trim() : null,
    };
    if (otp) {
      body['otp'] = otp.trim();
    }
    if (otpChallengeId) {
      body['otpChallengeId'] = otpChallengeId;
    }
    return this.http.post<TransferResponse>('/api/v1/transfers', body, { headers });
  }

  /** Sends a one-time code by (mock) email for this recipient and amount, or says to use the authenticator. */
  requestTransferOtp(recipient: RecipientInput, amount: number): Observable<TransferOtpRequest> {
    return this.http.post<TransferOtpRequest>('/api/v1/transfers/otp', { recipient, amount });
  }

  getReceipt(transferId: string): Observable<TransferReceipt> {
    return this.http.get<TransferReceipt>(
      `/api/v1/transfers/${encodeURIComponent(transferId)}/receipt`,
    );
  }

  listFavorites(): Observable<FavoriteTransfer[]> {
    return this.http.get<FavoriteTransfer[]>('/api/v1/favorites');
  }

  addFavorite(transferId: string, nickname: string | null): Observable<FavoriteTransfer> {
    return this.http.post<FavoriteTransfer>('/api/v1/favorites', {
      transferId,
      nickname: nickname?.trim() ? nickname.trim() : null,
    });
  }

  deleteFavorite(id: string): Observable<void> {
    return this.http.delete<void>(`/api/v1/favorites/${encodeURIComponent(id)}`);
  }

  mockMailbox(limit = 20): Observable<MockEmail[]> {
    return this.http.get<MockEmail[]>('/api/v1/mailbox', {
      params: new HttpParams().set('limit', String(limit)),
    });
  }

  getDailyLimit(): Observable<DailyLimit> {
    return this.http.get<DailyLimit>('/api/v1/wallets/me/daily-limit');
  }

  getTransactions(query: TransactionQuery = {}): Observable<TransactionPage> {
    const params = this.filterParams(query)
      .set('page', String(query.page ?? 0))
      .set('size', String(query.size ?? 20));
    return this.http.get<TransactionPage>('/api/v1/transactions', { params });
  }

  /** Keyset ("load more") page: stable while new transactions arrive, same cost at any depth. */
  getTransactionFeed(
    query: Omit<TransactionQuery, 'page' | 'size'> & {
      cursor?: string | null;
      limit?: number;
    } = {},
  ): Observable<TransactionFeed> {
    let params = this.filterParams(query).set('limit', String(query.limit ?? 20));
    if (query.cursor) {
      params = params.set('cursor', query.cursor);
    }
    return this.http.get<TransactionFeed>('/api/v1/transactions/feed', { params });
  }

  /** Downloads all transactions matching the filters (paging is ignored) as a CSV blob. */
  exportTransactionsCsv(query: Omit<TransactionQuery, 'page' | 'size'> = {}): Observable<Blob> {
    return this.http.get('/api/v1/transactions/export.csv', {
      params: this.filterParams(query),
      responseType: 'blob',
      // Large exports can take longer than the default request timeout.
      context: new HttpContext().set(REQUEST_TIMEOUT_MS, 60_000),
    });
  }

  /** Downloads a monthly PDF statement for the given YYYY-MM month (defaults to current month). */
  downloadStatementPdf(month?: string): Observable<Blob> {
    let params = new HttpParams();
    if (month?.trim()) {
      params = params.set('month', month.trim());
    }
    return this.http.get('/api/v1/transactions/statement.pdf', {
      params,
      responseType: 'blob',
      // Large exports can take longer than the default request timeout.
      context: new HttpContext().set(REQUEST_TIMEOUT_MS, 60_000),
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

  listSavedCards(): Observable<SavedCard[]> {
    return this.http.get<SavedCard[]>('/api/v1/cards');
  }

  deleteSavedCard(cardId: string): Observable<void> {
    return this.http.delete<void>(`/api/v1/cards/${encodeURIComponent(cardId)}`);
  }

  createCardTopupIntent(
    payload: {
      savedCardId?: string | null;
      cardNumber?: string;
      expMonth?: number;
      expYear?: number;
      cvv: string;
      holderName?: string;
      amount: number;
      saveCard?: boolean;
      nickname?: string;
    },
    idempotencyKey: string,
  ): Observable<CardTopupIntentView> {
    const headers = new HttpHeaders().set('Idempotency-Key', idempotencyKey);
    return this.http.post<CardTopupIntentView>('/api/v1/topups/card/intents', payload, { headers });
  }

  verifyCardTopup3ds(
    intentId: string,
    otp: string,
    simulateDecline = false,
  ): Observable<CardTopupIntentView> {
    return this.http.post<CardTopupIntentView>(
      `/api/v1/topups/card/intents/${encodeURIComponent(intentId)}/3ds/verify`,
      { otp, simulateDecline },
    );
  }

  generateIdempotencyKey(prefix: string): string {
    const source = globalThis.crypto;
    if (source?.randomUUID) {
      return `${prefix}-${source.randomUUID()}`;
    }
    if (!source?.getRandomValues) {
      throw new Error('Payment keys require Web Crypto.');
    }
    const bytes = source.getRandomValues(new Uint8Array(16));
    return `${prefix}-${Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join('')}`;
  }
}
