import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AdminWallet,
  AuditLogEntry,
  Page,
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

  private paging(page = 0, size = 20): HttpParams {
    return new HttpParams().set('page', String(page)).set('size', String(size));
  }
}
