import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { PageEntity } from '../../../domain/shared/page.entity';
import { PagedList } from './paged-list';

describe('PagedList', () => {
  const pageOf = (page: number): PageEntity<string> => ({
    items: [`row of page ${page}`],
    page,
    size: 10,
    totalElements: 21,
    totalPages: 3,
  });

  it('shows the page it was asked for and is busy until it arrives', () => {
    const answer = new Subject<PageEntity<string>>();
    const list = new PagedList<string>(() => answer, vi.fn());

    list.load(2);
    expect(list.loading()).toBe(true);
    answer.next(pageOf(2));

    expect(list.loading()).toBe(false);
    expect(list.items()).toEqual(['row of page 2']);
    expect([list.page(), list.pages(), list.total()]).toEqual([2, 3, 21]);
  });

  it('reloads the page on screen and ignores a page before the first', () => {
    const fetch = vi.fn((page: number) => of(pageOf(page)));
    const list = new PagedList<string>(fetch, vi.fn());

    list.load(1);
    list.reload();
    list.load(-1);

    expect(fetch.mock.calls).toEqual([
      [1, 10],
      [1, 10],
    ]);
  });

  it('keeps the rows on screen when a request fails', () => {
    const error = new Error('offline');
    const onError = vi.fn();
    const fetch = vi.fn((page: number) => of(pageOf(page)));
    const list = new PagedList<string>(fetch, onError);
    list.load(0);
    fetch.mockReturnValue(throwError(() => error));

    list.load(1);

    expect(onError).toHaveBeenCalledWith(error);
    expect(list.loading()).toBe(false);
    expect(list.page()).toBe(0);
    expect(list.items()).toEqual(['row of page 0']);
  });

  it('changes rows without a request', () => {
    const fetch = vi.fn((page: number) => of(pageOf(page)));
    const list = new PagedList<string>(fetch, vi.fn());
    list.load(0);

    list.updateItems((row) => row.toUpperCase());

    expect(list.items()).toEqual(['ROW OF PAGE 0']);
    expect(fetch).toHaveBeenCalledTimes(1);
  });
});
