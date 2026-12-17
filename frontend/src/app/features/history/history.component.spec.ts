import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { TransactionPage } from '../../core/models/wallet.models';
import { WalletApiService } from '../../core/services/wallet-api.service';
import { HistoryComponent } from './history.component';

describe('HistoryComponent', () => {
  const page = (pageNumber: number, totalPages: number): TransactionPage => ({
    items: [
      {
        id: `e-${pageNumber}`,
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
    page: pageNumber,
    size: 10,
    totalElements: totalPages * 10,
    totalPages,
  });

  let getTransactions: ReturnType<typeof vi.fn>;

  beforeEach(async () => {
    getTransactions = vi.fn((query: { page?: number }) => of(page(query.page ?? 0, 3)));
    await TestBed.configureTestingModule({
      imports: [HistoryComponent],
      providers: [{ provide: WalletApiService, useValue: { getTransactions } }],
    }).compileComponents();
  });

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

  it('loads the first page without filters', () => {
    render();

    expect(getTransactions).toHaveBeenCalledWith({
      type: '',
      from: undefined,
      to: undefined,
      page: 0,
      size: 10,
    });
  });

  it('filters by type and resets to page 0', () => {
    const fixture = render();
    const root = fixture.nativeElement as HTMLElement;

    button(root, 'Top Up').click();

    expect(getTransactions).toHaveBeenLastCalledWith(
      expect.objectContaining({ type: 'TOPUP', page: 0 }),
    );
  });

  it('pages forward and disables Prev on the first page', () => {
    const fixture = render();
    const root = fixture.nativeElement as HTMLElement;
    expect(button(root, 'Prev').disabled).toBe(true);

    button(root, 'Next').click();
    fixture.detectChanges();

    expect(getTransactions).toHaveBeenLastCalledWith(expect.objectContaining({ page: 1 }));
    expect(button(root, 'Prev').disabled).toBe(false);
  });

  it('shows the empty state when nothing matches', () => {
    getTransactions.mockReturnValue(
      of({ items: [], page: 0, size: 10, totalElements: 0, totalPages: 0 }),
    );
    const fixture = render();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'No transactions match your filters.',
    );
  });
});
