import { signal } from '@angular/core';
import { Observable } from 'rxjs';
import { PageEntity } from '../../../domain/shared/page.entity';

const PAGE_SIZE = 10;

/** One table of the back office that is read page by page. */
export class PagedList<T> {
  private readonly itemsSignal = signal<readonly T[]>([]);
  private readonly pageSignal = signal(0);
  private readonly pagesSignal = signal(0);
  private readonly totalSignal = signal(0);
  private readonly loadingSignal = signal(false);

  readonly items = this.itemsSignal.asReadonly();
  readonly page = this.pageSignal.asReadonly();
  readonly pages = this.pagesSignal.asReadonly();
  readonly total = this.totalSignal.asReadonly();
  readonly loading = this.loadingSignal.asReadonly();

  constructor(
    private readonly fetch: (page: number, size: number) => Observable<PageEntity<T>>,
    private readonly onError: (err: unknown) => void,
  ) {}

  load(page: number): void {
    if (page < 0) {
      return;
    }
    this.loadingSignal.set(true);
    this.fetch(page, PAGE_SIZE).subscribe({
      next: (res) => {
        this.itemsSignal.set(res.items);
        this.pageSignal.set(res.page);
        this.pagesSignal.set(res.totalPages);
        this.totalSignal.set(res.totalElements);
        this.loadingSignal.set(false);
      },
      error: (err: unknown) => {
        this.loadingSignal.set(false);
        this.onError(err);
      },
    });
  }

  /** Reads the page on screen again. */
  reload(): void {
    this.load(this.page());
  }

  /** Changes rows on screen without a request. */
  updateItems(change: (item: T) => T): void {
    this.itemsSignal.update((items) => items.map(change));
  }
}
