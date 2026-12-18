import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AppNotification } from '../models/wallet.models';

@Injectable({ providedIn: 'root' })
export class NotificationApiService {
  private readonly http = inject(HttpClient);

  list(limit = 20): Observable<AppNotification[]> {
    return this.http.get<AppNotification[]>('/api/v1/notifications', {
      params: new HttpParams().set('limit', String(limit)),
    });
  }

  unreadCount(): Observable<{ unread: number }> {
    return this.http.get<{ unread: number }>('/api/v1/notifications/unread-count');
  }

  markRead(id: string): Observable<void> {
    return this.http.post<void>(`/api/v1/notifications/${encodeURIComponent(id)}/read`, {});
  }

  markAllRead(): Observable<{ updated: number }> {
    return this.http.post<{ updated: number }>('/api/v1/notifications/read-all', {});
  }
}
