import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CreateScheduledTransferRequest, ScheduledTransfer } from '../models/wallet.models';

const BASE = '/api/v1/scheduled-transfers';

@Injectable({ providedIn: 'root' })
export class ScheduledTransferApiService {
  private readonly http = inject(HttpClient);

  list(): Observable<ScheduledTransfer[]> {
    return this.http.get<ScheduledTransfer[]>(BASE);
  }

  create(request: CreateScheduledTransferRequest): Observable<ScheduledTransfer> {
    const note = request.note?.trim() ? request.note.trim() : null;
    return this.http.post<ScheduledTransfer>(BASE, { ...request, note });
  }

  pause(id: string): Observable<ScheduledTransfer> {
    return this.http.post<ScheduledTransfer>(`${BASE}/${encodeURIComponent(id)}/pause`, {});
  }

  resume(id: string): Observable<ScheduledTransfer> {
    return this.http.post<ScheduledTransfer>(`${BASE}/${encodeURIComponent(id)}/resume`, {});
  }

  cancel(id: string): Observable<ScheduledTransfer> {
    return this.http.delete<ScheduledTransfer>(`${BASE}/${encodeURIComponent(id)}`);
  }
}
