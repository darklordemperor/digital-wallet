import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { onTestFinished, vi } from 'vitest';
import { TransactionFeed } from '../../core/models/wallet.models';
import { WalletApiService } from '../../core/api/wallet-api.service';
import { HistoryComponent } from './history.component';
import { signal } from '@angular/core';
import { provideEffects } from '@ngrx/effects';
import { provideState, provideStore } from '@ngrx/store';
import { AuthService } from '../../core/auth/auth.service';
import { sessionChanged } from '../../core/session/session.effects';
import { historyEffects, historyFeature } from './data-access';

describe('HistoryComponent', () => {
  const page = (id: string, nextCursor: string | null): TransactionFeed => ({
    items: [
      {
        id,
        entryType: 'TOPUP',
        direction: 'CREDIT',
        amount: 100,
        balanceAfter: 100,
        counterpartyEmail: null,
        referenceId: 'r-1',
        note: null,
        createdAt: '2026-12-17T08:00:00Z',
      },
    ],
    nextCursor,
    hasMore: nextCursor !== null,
  });

  let getTransactionFeed: ReturnType<typeof vi.fn>;
  let exportTransactionsCsv: ReturnType<typeof vi.fn>;
  let downloadStatementPdf: ReturnType<typeof vi.fn>;

  beforeEach(async () => {
    getTransactionFeed = vi.fn((query: { cursor?: string | null }) =>
      of(query.cursor ? page('e-2', null) : page('e-1', 'c-1')),
    );
    exportTransactionsCsv = vi.fn(() => of(new Blob(['csv'], { type: 'text/csv' })));
    downloadStatementPdf = vi.fn(() => of(new Blob(['pdf'], { type: 'application/pdf' })));
    await TestBed.configureTestingModule({
      imports: [HistoryComponent],
      providers: [
        provideRouter([]),
        {
          provide: WalletApiService,
          useValue: { getTransactionFeed, exportTransactionsCsv, downloadStatementPdf },
        },
        { provide: AuthService, useValue: { user: signal({ id: 'u-1' }) } },
        provideStore(),
        provideState(historyFeature),
        provideEffects(historyEffects, { sessionChanged }),
      ],
    }).compileComponents();
  });

  afterEach(() => vi.restoreAllMocks());

  function render() {
    const fixture = TestBed.createComponent(HistoryComponent);
    fixture.detectChanges();
    return fixture;
  }

  function button(root: HTMLElement, label: string): HTMLButtonElement {
    const found = Array.from(root.querySelectorAll('button')).find(
      (b) => b.textContent?.trim() === label,
    );
    if (!found) {
      throw new Error(`button "${label}" not found`);
    }
    return found;
  }

  /** jsdom has no object URLs; swaps them in for one test. */
  function stubObjectUrls() {
    const original = { create: URL.createObjectURL, revoke: URL.revokeObjectURL };
    const revokeUrl = vi.fn();
    URL.createObjectURL = vi.fn(() => 'blob:mock');
    URL.revokeObjectURL = revokeUrl;
    onTestFinished(() => {
      URL.createObjectURL = original.create;
      URL.revokeObjectURL = original.revoke;
    });
    return revokeUrl;
  }

  it('loads the first keyset page without filters', () => {
    render();

    expect(getTransactionFeed).toHaveBeenCalledWith({
      type: '',
      from: undefined,
      to: undefined,
      cursor: null,
      limit: 10,
    });
  });

  it('filters by type and starts again from the newest row', () => {
    const fixture = render();
    const root = fixture.nativeElement as HTMLElement;

    button(root, 'Top Up').click();

    expect(getTransactionFeed).toHaveBeenLastCalledWith(
      expect.objectContaining({ type: 'TOPUP', cursor: null }),
    );
  });

  it('appends older rows with the cursor and hides Load more at the end', () => {
    const fixture = render();
    const root = fixture.nativeElement as HTMLElement;

    button(root, 'Load more').click();
    fixture.detectChanges();

    expect(getTransactionFeed).toHaveBeenLastCalledWith(expect.objectContaining({ cursor: 'c-1' }));
    expect(root.textContent).toContain('Showing 2 transactions (end of history)');
    expect(
      Array.from(root.querySelectorAll('button')).some((b) => b.textContent?.includes('Load more')),
    ).toBe(false);
  });

  it('exports the current filters as a downloaded CSV file', () => {
    const revokeUrl = stubObjectUrls();
    const click = vi
      .spyOn(HTMLAnchorElement.prototype, 'click')
      .mockImplementation(() => undefined);
    const fixture = render();
    const root = fixture.nativeElement as HTMLElement;

    button(root, 'Top Up').click();
    button(root, 'Export CSV').click();

    expect(exportTransactionsCsv).toHaveBeenCalledWith({
      type: 'TOPUP',
      from: undefined,
      to: undefined,
    });
    expect(click).toHaveBeenCalledTimes(1);
    expect(revokeUrl).toHaveBeenCalledWith('blob:mock');
  });

  it('downloads the PDF statement of the chosen month', () => {
    stubObjectUrls();
    const saved: string[] = [];
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
      this: HTMLAnchorElement,
    ) {
      saved.push(this.download);
    });
    const root = render().nativeElement as HTMLElement;
    const month = root.querySelector<HTMLInputElement>('#statement-month')!;
    month.value = '2026-11';
    month.dispatchEvent(new Event('change'));

    button(root, 'Download Statement PDF').click();

    expect(downloadStatementPdf).toHaveBeenCalledWith('2026-11');
    expect(saved).toEqual(['statement-2026-11.pdf']);
  });

  it('says when a file could not be made and lets the user try again', () => {
    exportTransactionsCsv.mockReturnValue(throwError(() => new Error('offline')));
    const fixture = render();
    const root = fixture.nativeElement as HTMLElement;

    button(root, 'Export CSV').click();
    fixture.detectChanges();

    expect(root.querySelector('[role="alert"]')?.textContent).toContain(
      'Could not export transactions.',
    );
    expect(button(root, 'Export CSV').disabled).toBe(false);
  });

  it('shows the empty state when nothing matches', () => {
    getTransactionFeed.mockReturnValue(of({ items: [], nextCursor: null, hasMore: false }));
    const fixture = render();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'No transactions match your filters.',
    );
  });
});
