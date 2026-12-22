import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom, of, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { WalletApiService } from '../../core/api/wallet-api.service';
import { TransactionFeed } from '../../core/models/wallet.models';
import { WalletRepository } from '../../domain/repositories/wallet.repository';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { ViewTransactionFeedUseCase } from '../../domain/usecases/history/view-transaction-feed.use-case';
import { WalletRepositoryImpl } from './wallet.repository.impl';

const feed: TransactionFeed = {
  items: [
    {
      id: 'e-1',
      entryType: 'TRANSFER_OUT',
      direction: 'DEBIT',
      amount: 10,
      balanceAfter: 90,
      counterpartyEmail: 'bob@wallet.demo',
      referenceId: 't-1',
      note: 'Coffee',
      createdAt: '2026-12-20T04:00:00Z',
    },
  ],
  nextCursor: 'c-1',
  hasMore: true,
};

function setUp(getTransactionFeed: ReturnType<typeof vi.fn>) {
  TestBed.configureTestingModule({
    providers: [{ provide: WalletApiService, useValue: { getTransactionFeed } }],
  });
  return TestBed.inject(ViewTransactionFeedUseCase);
}

describe('WalletRepositoryImpl via ViewTransactionFeedUseCase', () => {
  it('is the WalletRepository bound in injection.ts', () => {
    setUp(vi.fn());
    expect(TestBed.inject(WalletRepository)).toBeInstanceOf(WalletRepositoryImpl);
  });

  it('sends filter + paging to the API and maps the DTO to entities', async () => {
    const getTransactionFeed = vi.fn(() => of(feed));
    const useCase = setUp(getTransactionFeed);

    const result = await firstValueFrom(
      useCase.execute({ filter: { type: 'TRANSFER_OUT' }, cursor: null, limit: 10 }),
    );

    expect(getTransactionFeed).toHaveBeenCalledWith({
      type: 'TRANSFER_OUT',
      cursor: null,
      limit: 10,
    });
    const entity = result.fold(
      () => null,
      (value) => value,
    );
    expect(entity).toEqual({ items: feed.items, nextCursor: 'c-1', hasMore: true });
    expect(entity?.items[0]).not.toBe(feed.items[0]); // a copy, not the DTO object
  });

  it('returns a Left FailureEntity instead of erroring', async () => {
    const useCase = setUp(
      vi.fn(() =>
        throwError(
          () =>
            new HttpErrorResponse({
              status: 400,
              error: { code: 'VALIDATION_ERROR', detail: 'Bad date' },
            }),
        ),
      ),
    );

    const result = await firstValueFrom(useCase.execute({ filter: {}, cursor: null, limit: 10 }));

    const failure = result.fold(
      (f) => f,
      () => null,
    );
    expect(failure).toBeInstanceOf(FailureEntity);
    expect(failure?.code).toBe('VALIDATION_ERROR');
    expect(failure?.message).toBe('Bad date');
  });
});
