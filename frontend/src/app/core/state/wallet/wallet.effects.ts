import { inject } from '@angular/core';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import { Action } from '@ngrx/store';
import { catchError, filter, map, of, switchMap, takeUntil } from 'rxjs';
import { ViewWalletUseCase } from '../../../domain/usecases/wallet/view-wallet.use-case';
import { AuthService } from '../../auth/auth.service';
import { SessionActions } from '../../session/session.actions';
import { WalletActions } from './wallet.actions';

/**
 * switchMap: a newer load (e.g. right after a transfer) cancels the older request. takeUntil(userChanged)
 * cancels it on logout, and the userId captured at request time lets the reducer drop a late answer that
 * belongs to the previous account.
 */
export const loadWallet = createEffect(
  (
    actions$ = inject(Actions),
    viewWallet = inject(ViewWalletUseCase),
    auth = inject(AuthService),
  ) =>
    actions$.pipe(
      ofType(WalletActions.loadRequested, WalletActions.moneyMoved),
      map(() => auth.user()?.id ?? null),
      filter((userId): userId is string => userId !== null),
      switchMap((userId) => {
        const failed = () =>
          WalletActions.loadFailed({ error: 'Could not load your wallet.', userId });
        return viewWallet.execute().pipe(
          map((result) =>
            result.fold<Action>(failed, (wallet) =>
              WalletActions.loadSucceeded({ wallet, userId }),
            ),
          ),
          // Unexpected (non-HTTP) errors must not kill the effect either.
          catchError(() => of(failed())),
          takeUntil(actions$.pipe(ofType(SessionActions.userChanged))),
        );
      }),
    ),
  { functional: true },
);
