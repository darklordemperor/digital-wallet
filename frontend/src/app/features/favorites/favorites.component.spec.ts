import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { WalletApiService } from '../../core/services/wallet-api.service';
import { FavoritesComponent } from './favorites.component';

describe('FavoritesComponent', () => {
  it('lists favorites linking to a pre-filled transfer and removes one', () => {
    const api = {
      listFavorites: vi.fn(() =>
        of([
          {
            id: 'f-1',
            nickname: 'Bob rent',
            recipientType: 'BANK_ACCOUNT',
            bankCode: '014',
            recipientValue: '2222222222',
            recipientDisplay: 'SCB xxx-x-x2222-x',
            recipientName: 'Bob N***',
            amount: 5000,
            note: 'Rent',
            createdAt: '2026-12-19T00:00:00Z',
          },
        ]),
      ),
      deleteFavorite: vi.fn(() => of(undefined)),
    };
    TestBed.configureTestingModule({
      imports: [FavoritesComponent],
      providers: [provideRouter([]), { provide: WalletApiService, useValue: api }],
    });
    const fixture = TestBed.createComponent(FavoritesComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    const link = root.querySelector<HTMLAnchorElement>('a[aria-label="Transfer again: Bob rent"]')!;
    expect(link.getAttribute('href')).toBe('/transfer?favorite=f-1');
    expect(root.textContent).toContain('5,000.00');

    root.querySelector<HTMLButtonElement>('button[aria-label="Remove favorite Bob rent"]')!.click();
    fixture.detectChanges();
    expect(api.deleteFavorite).toHaveBeenCalledWith('f-1');
    expect(root.querySelector('[data-testid="favorites-empty"]')).not.toBeNull();
  });
});
