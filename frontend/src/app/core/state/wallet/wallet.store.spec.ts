import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideMockActions } from '@ngrx/effects/testing';
import { Action } from '@ngrx/store';
import { Observable, Subject, of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService } from '../../auth/auth.service';
import { WalletSummary } from '../../models/wallet.models';
import { WalletApiService } from '../../api/wallet-api.service';
import { maskWalletAction, maskWalletState } from './devtools-sanitizers';
import { SessionActions } from '../../session/session.actions';
import { WalletActions } from './wallet.actions';
import { loadWallet } from './wallet.effects';
import { initialWalletState, selectWallet, walletFeature } from './wallet.reducer';

const wallet = { balance: 100, email: 'a@example.com', fullName: 'Alice' } as WalletSummary;
const reducer = walletFeature.reducer;

describe('wallet reducer & selectors', () => {
  it('loads for the current user and ignores answers for another account', () => {
    let state = reducer(initialWalletState, SessionActions.userChanged({ userId: 'u-1' }));
    state = reducer(state, WalletActions.loadRequested());
    expect(state.loading).toBe(true);

    const stale = reducer(state, WalletActions.loadSucceeded({ wallet, userId: 'u-0' }));
    expect(stale.wallet).toBeNull();

    state = reducer(state, WalletActions.loadSucceeded({ wallet, userId: 'u-1' }));
    expect(selectWallet.projector(state)).toEqual(wallet);
    expect(state.loading).toBe(false);
  });

  it('clears everything when the user changes or logs out', () => {
    let state = reducer(initialWalletState, SessionActions.userChanged({ userId: 'u-1' }));
    state = reducer(state, WalletActions.loadSucceeded({ wallet, userId: 'u-1' }));
    state = reducer(state, SessionActions.userChanged({ userId: null }));
    expect(state).toEqual({ ...initialWalletState, userId: null });
  });

  it('records a failure without dropping the last known balance', () => {
    let state = reducer(initialWalletState, SessionActions.userChanged({ userId: 'u-1' }));
    state = reducer(state, WalletActions.loadSucceeded({ wallet, userId: 'u-1' }));
    state = reducer(state, WalletActions.loadFailed({ error: 'x', userId: 'u-1' }));
    expect(state.wallet).toEqual(wallet);
    expect(state.error).toBe('x');
  });
});

describe('loadWallet effect', () => {
  function setup(getMyWallet: () => Observable<WalletSummary>) {
    const actions$ = new Subject<Action>();
    const user = signal<{ id: string } | null>({ id: 'u-1' });
    TestBed.configureTestingModule({
      providers: [
        provideMockActions(() => actions$),
        { provide: WalletApiService, useValue: { getMyWallet: vi.fn(getMyWallet) } },
        { provide: AuthService, useValue: { user } },
      ],
    });
    const out: Action[] = [];
    TestBed.runInInjectionContext(() => loadWallet()).subscribe((a) => out.push(a));
    return { actions$, user, out };
  }

  it('tags the result with the account that asked', () => {
    const { actions$, out } = setup(() => of(wallet));
    actions$.next(WalletActions.moneyMoved());
    expect(out).toEqual([WalletActions.loadSucceeded({ wallet, userId: 'u-1' })]);
  });

  it('turns an HTTP error into Load Failed and keeps working', () => {
    let fail = true;
    const { actions$, out } = setup(() => (fail ? throwError(() => new Error('500')) : of(wallet)));
    actions$.next(WalletActions.loadRequested());
    fail = false;
    actions$.next(WalletActions.loadRequested());
    expect(out.map((a) => a.type)).toEqual([
      WalletActions.loadFailed.type,
      WalletActions.loadSucceeded.type,
    ]);
  });

  it('cancels an in-flight request when the user changes', () => {
    const response = new Subject<WalletSummary>();
    const { actions$, out } = setup(() => response);
    actions$.next(WalletActions.loadRequested());
    actions$.next(SessionActions.userChanged({ userId: 'u-2' }));
    response.next(wallet);
    expect(out).toEqual([]);
  });
});

describe('devtools sanitizers', () => {
  it('mask personal data', () => {
    const state = maskWalletState({ wallet: { ...initialWalletState, wallet } }) as {
      wallet: { wallet: Record<string, unknown> };
    };
    expect(state.wallet.wallet['email']).toBe('***');
    const action = maskWalletAction(
      WalletActions.loadSucceeded({ wallet, userId: 'u' }),
    ) as unknown as {
      wallet: Record<string, unknown>;
    };
    expect(action.wallet['balance']).toBe('***');
  });
});
