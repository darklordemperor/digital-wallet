import { inject } from '@angular/core';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import { Action, Store } from '@ngrx/store';
import {
  catchError,
  exhaustMap,
  filter,
  map,
  of,
  switchMap,
  takeUntil,
  withLatestFrom,
} from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { isHandledGlobally } from '../../../core/errors/http-error';
import { SessionActions } from '../../../core/session/session.actions';
import { WalletActions } from '../../../core/state/wallet/wallet.actions';
import { ViewTransactionFeedUseCase } from '../../../domain/usecases/history/view-transaction-feed.use-case';
import { HistoryActions, HistoryFilters, filtersKey } from './history.actions';
import { historyFeature } from './history.reducer';

const HISTORY_PAGE_SIZE = 10;

function fetchPage(
  viewFeed: ViewTransactionFeedUseCase,
  filters: HistoryFilters,
  cursor: string | null,
  userId: string,
) {
  const key = filtersKey(filters);
  const failed = (reported: boolean) =>
    HistoryActions.pageFailed({
      error: $localize`:@@history.load-failed:Could not load transactions.`,
      reported,
      userId,
      filtersKey: key,
    });
  return viewFeed.execute({ filter: filters, cursor, limit: HISTORY_PAGE_SIZE }).pipe(
    map((result) =>
      result.fold<Action>(
        (failure) => failed(failure.handledGlobally),
        (feed) =>
          HistoryActions.pageLoaded({
            items: [...feed.items],
            nextCursor: feed.nextCursor,
            append: cursor !== null,
            userId,
            filtersKey: key,
          }),
      ),
    ),
    // Unexpected (non-HTTP) errors must not kill the effect either.
    catchError((err: unknown) => of(failed(isHandledGlobally(err)))),
  );
}

/** First page: switchMap, so changing filters again (or a refresh) cancels the previous search. */
export const loadFirstPage = createEffect(
  (
    actions$ = inject(Actions),
    store = inject(Store),
    viewFeed = inject(ViewTransactionFeedUseCase),
    auth = inject(AuthService),
  ) =>
    actions$.pipe(
      ofType(
        HistoryActions.filtersChanged,
        HistoryActions.refreshRequested,
        WalletActions.moneyMoved,
      ),
      withLatestFrom(store.select(historyFeature.selectFilters)),
      map(([, filters]) => ({ filters, userId: auth.user()?.id ?? null })),
      filter((req): req is { filters: HistoryFilters; userId: string } => req.userId !== null),
      switchMap(({ filters, userId }) =>
        fetchPage(viewFeed, filters, null, userId).pipe(
          takeUntil(actions$.pipe(ofType(SessionActions.userChanged))),
        ),
      ),
    ),
  { functional: true },
);

/**
 * Next page: exhaustMap ignores extra "Load more" clicks while one page is loading (no duplicate pages).
 * A filter change or logout during the request cancels it.
 */
export const loadNextPage = createEffect(
  (
    actions$ = inject(Actions),
    store = inject(Store),
    viewFeed = inject(ViewTransactionFeedUseCase),
    auth = inject(AuthService),
  ) =>
    actions$.pipe(
      ofType(HistoryActions.nextPageRequested),
      withLatestFrom(
        store.select(historyFeature.selectFilters),
        store.select(historyFeature.selectNextCursor),
      ),
      map(([, filters, cursor]) => ({ filters, cursor, userId: auth.user()?.id ?? null })),
      filter(
        (req): req is { filters: HistoryFilters; cursor: string; userId: string } =>
          req.cursor !== null && req.userId !== null,
      ),
      exhaustMap(({ filters, cursor, userId }) =>
        fetchPage(viewFeed, filters, cursor, userId).pipe(
          takeUntil(
            actions$.pipe(ofType(HistoryActions.filtersChanged, SessionActions.userChanged)),
          ),
        ),
      ),
    ),
  { functional: true },
);
