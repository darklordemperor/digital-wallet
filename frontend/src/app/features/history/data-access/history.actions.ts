import { createActionGroup, emptyProps, props } from '@ngrx/store';
import {
  TransactionEntity,
  TransactionType,
} from '../../../domain/entities/wallet/transaction.entity';

export interface HistoryFilters {
  type: TransactionType | '';
  from?: string;
  to?: string;
}

export const HistoryActions = createActionGroup({
  source: 'History',
  events: {
    /** New filter set: start again from the newest row (switchMap cancels the old search). */
    'Filters Changed': props<{ filters: HistoryFilters }>(),
    /** "Load more" with the current cursor (exhaustMap ignores clicks while a page is loading). */
    'Next Page Requested': emptyProps(),
    'Refresh Requested': emptyProps(),
    'Page Loaded': props<{
      items: TransactionEntity[];
      nextCursor: string | null;
      append: boolean;
      userId: string;
      filtersKey: string;
    }>(),
    /** reported: the global error interceptor already told the user (offline, 5xx, 429). */
    'Page Failed': props<{
      error: string;
      reported: boolean;
      userId: string;
      filtersKey: string;
    }>(),
  },
});

export function filtersKey(filters: HistoryFilters): string {
  return JSON.stringify([filters.type, filters.from ?? null, filters.to ?? null]);
}
