import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AdminTransaction,
  AdminWallet,
  AuditLogEntry,
  Page,
  DailyLimit,
  ReconciliationReport,
  WalletStatus,
  WalletStatusResponse,
} from '../models/wallet.models';

export interface AdminWalletQuery {
  email?: string;
  status?: WalletStatus | '';
  page?: number;
  size?: number;
}

export interface AuditLogQuery {
  action?: string;
  entityId?: string;
  page?: number;
  size?: number;
}

@Injectable({ providedIn: 'root' })
export class AdminApiService {
  private readonly http = inject(HttpClient);

  listWallets(query: AdminWalletQuery = {}): Observable<Page<AdminWallet>> {
    let params = this.paging(query.page, query.size);
    if (query.email?.trim()) {
      params = params.set('email', query.email.trim());
    }
    if (query.status) {
      params = params.set('status', query.status);
    }
    return this.http.get<Page<AdminWallet>>('/api/v1/admin/wallets', { params });
  }

  changeWalletStatus(
    walletId: string,
    status: WalletStatus,
    reason: string,
  ): Observable<WalletStatusResponse> {
    return this.http.patch<WalletStatusResponse>(
      `/api/v1/admin/wallets/${encodeURIComponent(walletId)}/status`,
      { status, reason: reason.trim() },
    );
  }

  /** {@code null} clears the wallet override so the server default applies. */
  changeDailyLimit(
    walletId: string,
    dailyLimit: number | null,
    reason: string,
  ): Observable<DailyLimit> {
    return this.http.put<DailyLimit>(
      `/api/v1/admin/wallets/${encodeURIComponent(walletId)}/daily-limit`,
      { dailyLimit, reason: reason.trim() },
    );
  }

  /** The key is kept by the caller across retries so a repeated click cannot reverse twice. */
  reverseTransfer(
    transferId: string,
    reason: string,
    idempotencyKey: string,
  ): Observable<{ reversalId: string; transferId: string; amount: number }> {
    return this.http.post<{ reversalId: string; transferId: string; amount: number }>(
      `/api/v1/admin/transfers/${encodeURIComponent(transferId)}/reversal`,
      { reason: reason.trim() },
      { headers: new HttpHeaders({ 'Idempotency-Key': idempotencyKey }) },
    );
  }

  runReconciliation(): Observable<ReconciliationReport> {
    return this.http.post<ReconciliationReport>('/api/v1/admin/reconciliation', {});
  }

  listAuditLogs(query: AuditLogQuery = {}): Observable<Page<AuditLogEntry>> {
    let params = this.paging(query.page, query.size);
    if (query.action) {
      params = params.set('action', query.action);
    }
    if (query.entityId) {
      params = params.set('entityId', query.entityId);
    }
    return this.http.get<Page<AuditLogEntry>>('/api/v1/admin/audit-logs', { params });
  }

  listTransactions(
    query: { email?: string; type?: string; page?: number; size?: number } = {},
  ): Observable<Page<AdminTransaction>> {
    let params = this.paging(query.page, query.size);
    if (query.email?.trim()) {
      params = params.set('email', query.email.trim());
    }
    if (query.type) {
      params = params.set('type', query.type);
    }
    return this.http.get<Page<AdminTransaction>>('/api/v1/admin/transactions', { params });
  }

  private paging(page = 0, size = 20): HttpParams {
    return new HttpParams().set('page', String(page)).set('size', String(size));
  }
}
