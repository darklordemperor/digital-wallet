import { Injectable, inject } from '@angular/core';
import { Store } from '@ngrx/store';
import { HistoryActions, HistoryFilters } from './history.actions';
import { historyFeature } from './history.reducer';

@Injectable({ providedIn: 'root' })
export class HistoryFacade {
  private readonly store = inject(Store);

  readonly items = this.store.selectSignal(historyFeature.selectAll);
  readonly loading = this.store.selectSignal(historyFeature.selectLoading);
  readonly error = this.store.selectSignal(historyFeature.selectError);
  readonly errorReported = this.store.selectSignal(historyFeature.selectErrorReported);
  readonly hasMore = this.store.selectSignal(historyFeature.selectHasMore);

  setFilters(filters: HistoryFilters): void {
    this.store.dispatch(HistoryActions.filtersChanged({ filters }));
  }

  loadMore(): void {
    this.store.dispatch(HistoryActions.nextPageRequested());
  }

  refresh(): void {
    this.store.dispatch(HistoryActions.refreshRequested());
  }
}
