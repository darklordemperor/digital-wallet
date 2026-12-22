import { Injectable, inject } from '@angular/core';
import { WalletApiService } from '../../core/api/wallet-api.service';
import { IdempotencyKeyProvider } from '../../domain/shared/idempotency-key.provider';

/** The wallet API client generates prefixed keys using Web Crypto. */
@Injectable()
export class IdempotencyKeyProviderImpl extends IdempotencyKeyProvider {
  private readonly api = inject(WalletApiService);

  next(prefix: string): string {
    return this.api.generateIdempotencyKey(prefix);
  }
}
