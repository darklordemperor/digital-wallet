import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import {
  AdminTransaction,
  AdminWallet,
  AuditLogEntry,
  DailyLimit,
  Page,
  ReconciliationReport,
  RiskAlert,
  StatementJobRun,
  WalletStatus,
  WalletStatusResponse,
  WebhookDelivery,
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

  statementJobs(): Observable<StatementJobRun[]> {
    return this.http.get<StatementJobRun[]>('/api/v1/admin/statement-jobs');
  }

  /** Runs a closed month, or resumes it from its checkpoint after a failure (backend audits the call). */
  runStatementJob(month: string): Observable<StatementJobRun> {
    return this.http.post<StatementJobRun>('/api/v1/admin/statement-jobs', null, {
      params: new HttpParams().set('month', month),
    });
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

  listWebhooks(page = 0, size = 10): Observable<Page<WebhookDelivery>> {
    return this.http.get<Page<WebhookDelivery>>('/api/v1/admin/webhooks', {
      params: this.paging(page, size),
    });
  }

  retryWebhook(deliveryId: string): Observable<WebhookDelivery> {
    return this.http.post<WebhookDelivery>(
      `/api/v1/admin/webhooks/${encodeURIComponent(deliveryId)}/retry`,
      {},
    );
  }

  listRiskAlerts(
    query: { status?: string; page?: number; size?: number } = {},
  ): Observable<Page<RiskAlert>> {
    let params = this.paging(query.page, query.size);
    if (query.status) {
      params = params.set('status', query.status);
    }
    return this.http.get<Page<RiskAlert>>('/api/v1/admin/risk-alerts', { params });
  }

  dismissRiskAlert(alertId: string): Observable<RiskAlert> {
    return this.http.post<RiskAlert>(
      `/api/v1/admin/risk-alerts/${encodeURIComponent(alertId)}/dismiss`,
      {},
    );
  }

  freezeFromRiskAlert(alertId: string): Observable<RiskAlert> {
    return this.http.post<RiskAlert>(
      `/api/v1/admin/risk-alerts/${encodeURIComponent(alertId)}/freeze`,
      {},
    );
  }

  private paging(page = 0, size = 20): HttpParams {
    return new HttpParams().set('page', String(page)).set('size', String(size));
  }
}
