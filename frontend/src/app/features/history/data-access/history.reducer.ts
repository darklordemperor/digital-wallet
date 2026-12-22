import { EntityState, createEntityAdapter } from '@ngrx/entity';
import { createFeature, createReducer, createSelector, on } from '@ngrx/store';
import { TransactionEntity } from '../../../domain/entities/wallet/transaction.entity';
import { SessionActions } from '../../../core/session/session.actions';
import { WalletActions } from '../../../core/state/wallet/wallet.actions';
import { HistoryActions, HistoryFilters, filtersKey } from './history.actions';

/** Entities by id: a row that appears on two pages (new rows arrived in between) is stored once. */
export const historyAdapter = createEntityAdapter<TransactionEntity>({
  sortComparer: (a, b) => b.createdAt.localeCompare(a.createdAt) || b.id.localeCompare(a.id),
});

export interface HistoryState extends EntityState<TransactionEntity> {
  userId: string | null;
  filters: HistoryFilters;
  nextCursor: string | null;
  loading: boolean;
  error: string | null;
  /** The error was already shown by the global error layer; the page must not toast it again. */
  errorReported: boolean;
}

const initialFilters: HistoryFilters = { type: '' };

export const initialHistoryState: HistoryState = historyAdapter.getInitialState({
  userId: null,
  filters: initialFilters,
  nextCursor: null,
  loading: false,
  error: null,
  errorReported: false,
});

export const historyFeature = createFeature({
  name: 'history',
  reducer: createReducer(
    initialHistoryState,
    on(SessionActions.userChanged, (state, { userId }) =>
      userId === state.userId ? state : { ...initialHistoryState, userId },
    ),
    on(HistoryActions.filtersChanged, (state, { filters }) =>
      historyAdapter.removeAll({ ...state, filters, nextCursor: null, loading: true, error: null }),
    ),
    on(HistoryActions.refreshRequested, WalletActions.moneyMoved, (state) => ({
      ...state,
      loading: true,
      error: null,
    })),
    on(HistoryActions.nextPageRequested, (state) =>
      state.nextCursor ? { ...state, loading: true, error: null } : state,
    ),
    on(HistoryActions.pageLoaded, (state, action) => {
      if (action.userId !== state.userId || action.filtersKey !== filtersKey(state.filters)) {
        return state; // answer for another account or an older filter set
      }
      const next = { ...state, nextCursor: action.nextCursor, loading: false };
      return action.append
        ? historyAdapter.upsertMany(action.items, next)
        : historyAdapter.setAll(action.items, next);
    }),
    on(HistoryActions.pageFailed, (state, action) =>
      action.userId !== state.userId || action.filtersKey !== filtersKey(state.filters)
        ? state
        : { ...state, loading: false, error: action.error, errorReported: action.reported },
    ),
  ),
  extraSelectors: ({ selectHistoryState, selectNextCursor }) => ({
    ...historyAdapter.getSelectors(selectHistoryState),
    selectHasMore: createSelector(selectNextCursor, (cursor) => cursor !== null),
  }),
});
