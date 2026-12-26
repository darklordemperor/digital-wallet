import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { BankTransfer, CreateBankTransfer, TransferOtpRequest } from '../models/wallet.models';

const BASE = '/api/v1/bank-transfers';

@Injectable({ providedIn: 'root' })
export class BankTransferApiService {
  private readonly http = inject(HttpClient);

  list(): Observable<BankTransfer[]> {
    return this.http.get<BankTransfer[]>(BASE);
  }

  requestOtp(accountNumber: string, amount: number): Observable<TransferOtpRequest> {
    return this.http.post<TransferOtpRequest>(`${BASE}/otp`, { accountNumber, amount });
  }

  create(request: CreateBankTransfer, idempotencyKey: string): Observable<BankTransfer> {
    return this.http.post<BankTransfer>(BASE, request, {
      headers: { 'Idempotency-Key': idempotencyKey },
    });
  }
}
