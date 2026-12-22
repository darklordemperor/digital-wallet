import {
  Observable,
  SchedulerLike,
  asyncScheduler,
  catchError,
  combineLatest,
  debounceTime,
  distinctUntilChanged,
  map,
  of,
  shareReplay,
  startWith,
  switchMap,
} from 'rxjs';
import { SavedRecipientEntity } from '../../domain/entities/recipient/recipient.entity';

export type RecipientSearchState =
  | { status: 'idle' }
  | { status: 'loading' }
  | { status: 'results'; items: readonly SavedRecipientEntity[] }
  | { status: 'empty' }
  | { status: 'error' };

export const SEARCH_DEBOUNCE_MS = 300;

/**
 * Autocomplete pipeline, kept free of Angular so marble tests can drive it with a TestScheduler:
 *
 * - map(trim) + debounceTime + distinctUntilChanged: one request per pause in typing, none for the same text
 * - combineLatest with the bank filter: either input changing starts a new search
 * - switchMap: a new search cancels the HTTP request of the previous one, so a slow old answer never wins
 * - catchError INSIDE switchMap: one failed search shows an error but the next keystroke searches again
 *   (outside, the error would complete the whole stream)
 * - startWith: "idle" before typing and "loading" while each request runs
 * - shareReplay(refCount): template bindings share one subscription and one request
 */
export function createRecipientSearch(
  query$: Observable<string>,
  bankCode$: Observable<string>,
  search: (query: string, bankCode: string) => Observable<readonly SavedRecipientEntity[]>,
  scheduler: SchedulerLike = asyncScheduler,
): Observable<RecipientSearchState> {
  const query = query$.pipe(
    map((value) => value.trim()),
    debounceTime(SEARCH_DEBOUNCE_MS, scheduler),
    distinctUntilChanged(),
  );
  const bank = bankCode$.pipe(distinctUntilChanged());
  return combineLatest([query, bank]).pipe(
    switchMap(([text, bankCode]) => {
      if (!text) {
        return of<RecipientSearchState>({ status: 'idle' });
      }
      return search(text, bankCode).pipe(
        map((items): RecipientSearchState =>
          items.length ? { status: 'results', items } : { status: 'empty' },
        ),
        startWith<RecipientSearchState>({ status: 'loading' }),
        catchError(() => of<RecipientSearchState>({ status: 'error' })),
      );
    }),
    startWith<RecipientSearchState>({ status: 'idle' }),
    shareReplay({ bufferSize: 1, refCount: true }),
  );
}
