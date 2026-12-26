import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { MfaSetup, MfaStatus, SignedInDevice, UserProfile } from '../models/wallet.models';

@Injectable({ providedIn: 'root' })
export class AccountApiService {
  private readonly http = inject(HttpClient);

  getProfile(): Observable<UserProfile> {
    return this.http.get<UserProfile>('/api/v1/me/profile');
  }

  updateProfile(payload: {
    firstName: string;
    lastName: string | null;
    nickname: string | null;
    avatarUrl: string | null;
  }): Observable<UserProfile> {
    return this.http.put<UserProfile>('/api/v1/me/profile', payload);
  }

  changePassword(currentPassword: string, newPassword: string): Observable<void> {
    return this.http.post<void>('/api/v1/me/password', { currentPassword, newPassword });
  }

  sendEmailVerification(): Observable<void> {
    return this.http.post<void>('/api/v1/me/email/verification', null);
  }

  sessions(): Observable<SignedInDevice[]> {
    return this.http.get<SignedInDevice[]>('/api/v1/me/sessions');
  }

  endSession(id: string): Observable<void> {
    return this.http.delete<void>(`/api/v1/me/sessions/${id}`);
  }

  endOtherSessions(): Observable<void> {
    return this.http.delete<void>('/api/v1/me/sessions');
  }

  mfaStatus(): Observable<MfaStatus> {
    return this.http.get<MfaStatus>('/api/v1/me/2fa');
  }

  mfaSetup(): Observable<MfaSetup> {
    return this.http.post<MfaSetup>('/api/v1/me/2fa/setup', {});
  }

  mfaEnable(code: string): Observable<{ recoveryCodes: string[] }> {
    return this.http.post<{ recoveryCodes: string[] }>('/api/v1/me/2fa/enable', {
      code: code.trim(),
    });
  }

  mfaDisable(password: string, code: string): Observable<void> {
    return this.http.post<void>('/api/v1/me/2fa/disable', { password, code: code.trim() });
  }
}
