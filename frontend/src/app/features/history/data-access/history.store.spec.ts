import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideEffects } from '@ngrx/effects';
import { Store, provideState, provideStore } from '@ngrx/store';
import { Subject } from 'rxjs';
import { vi } from 'vitest';
import { AuthService } from '../../../core/auth/auth.service';
import { TransactionFeed, TransactionItem } from '../../../core/models/wallet.models';
import { WalletApiService } from '../../../core/api/wallet-api.service';
import { sessionChanged } from '../../../core/session/session.effects';
import { HistoryFacade } from './history.facade';
import { historyEffects, historyFeature } from './index';

function row(id: string, createdAt: string): TransactionItem {
  return { id, createdAt, entryType: 'TOPUP', direction: 'CREDIT', amount: 1 } as TransactionItem;
}

describe('history store (Entity + Effects)', () => {
  let responses: Subject<TransactionFeed>[];
  let calls: { cursor?: string | null; type?: string }[];
  const user = signal<{ id: string } | null>({ id: 'u-1' });

  function setup() {
    responses = [];
    calls = [];
    user.set({ id: 'u-1' });
    TestBed.configureTestingModule({
      providers: [
        provideStore(),
        provideState(historyFeature),
        provideEffects(historyEffects, { sessionChanged }),
        { provide: AuthService, useValue: { user } },
        {
          provide: WalletApiService,
          useValue: {
            getTransactionFeed: vi.fn((q: { cursor?: string | null; type?: string }) => {
              calls.push(q);
              const response = new Subject<TransactionFeed>();
              responses.push(response);
              return response;
            }),
          },
        },
      ],
    });
    return { facade: TestBed.inject(HistoryFacade), store: TestBed.inject(Store) };
  }

  function answer(index: number, items: TransactionItem[], nextCursor: string | null) {
    responses[index].next({ items, nextCursor, hasMore: nextCursor !== null });
    responses[index].complete();
    TestBed.tick();
  }

  it('ignores extra "Load more" clicks while a page is loading and merges duplicates by id', () => {
    const { facade } = setup();
    facade.setFilters({ type: '' });
    answer(0, [row('b', '2026-12-02'), row('a', '2026-12-01')], 'c1');

    facade.loadMore();
    facade.loadMore();
    facade.loadMore();
    expect(calls).toHaveLength(2);
    answer(1, [row('a', '2026-12-01'), row('z', '2026-11-30')], null);

    expect(facade.items().map((t) => t.id)).toEqual(['b', 'a', 'z']);
    expect(facade.hasMore()).toBe(false);
  });

  it('cancels the old search when filters change mid-request and resets paging', () => {
    const { facade } = setup();
    facade.setFilters({ type: '' });
    facade.setFilters({ type: 'TOPUP' });
    expect(calls.map((c) => c.type)).toEqual(['', 'TOPUP']);
    expect(responses[0].observed).toBe(false);

    answer(1, [row('t', '2026-12-03')], null);
    expect(facade.items().map((t) => t.id)).toEqual(['t']);
  });

  it('shows an error and loads again on retry', () => {
    const { facade } = setup();
    facade.setFilters({ type: '' });
    responses[0].error(new Error('500'));
    TestBed.tick();
    expect(facade.error()).toBe('Could not load transactions.');

    facade.refresh();
    answer(1, [row('r', '2026-12-04')], null);
    expect(facade.error()).toBeNull();
    expect(facade.items()).toHaveLength(1);
  });

  it('drops every entity when the account changes and ignores the old answer', () => {
    const { facade } = setup();
    facade.setFilters({ type: '' });
    answer(0, [row('mine', '2026-12-05')], 'c1');
    facade.loadMore();

    user.set({ id: 'u-2' });
    TestBed.tick();
    expect(facade.items()).toEqual([]);
    expect(responses[1].observed).toBe(false);
  });
});
