import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FavoriteTransfer } from '../../core/models/wallet.models';
import { recipientIcon } from '../../core/services/recipient-api.service';
import { WalletApiService } from '../../core/services/wallet-api.service';

/** Dashboard row of favorite transfers; each opens the Transfer page pre-filled. */
@Component({
  selector: 'app-favorites',
  imports: [DecimalPipe, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="bg-white rounded-2xl border border-slate-200 shadow-sm p-5 sm:p-6"
      aria-labelledby="favorites-title"
    >
      <div class="flex items-baseline justify-between gap-2 mb-3">
        <h2 id="favorites-title" class="text-base font-semibold text-slate-900">★ Favorites</h2>
        <span class="text-xs text-slate-500">Add one from any transfer receipt</span>
      </div>

      @if (favorites().length === 0) {
        <p class="text-sm text-slate-500" data-testid="favorites-empty">
          No favorites yet. After a transfer, tap “☆ Add to favorites” on the receipt.
        </p>
      } @else {
        <ul class="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          @for (f of favorites(); track f.id) {
            <li
              class="relative rounded-xl border border-slate-200 hover:border-blue-400 hover:bg-sky-50/40"
            >
              <a
                routerLink="/transfer"
                [queryParams]="{ favorite: f.id }"
                class="flex items-center gap-3 p-3 pr-9"
                [attr.aria-label]="'Transfer again: ' + f.nickname"
              >
                <img
                  [src]="icon(f.recipientType, f.bankCode)"
                  alt=""
                  width="24"
                  height="24"
                  class="h-6 w-6 shrink-0"
                />
                <span class="min-w-0">
                  <span class="block text-sm font-semibold text-slate-900 truncate">{{
                    f.nickname
                  }}</span>
                  <span class="block text-xs text-slate-500 font-money truncate">{{
                    f.recipientDisplay
                  }}</span>
                </span>
                <span
                  class="ml-auto font-money text-sm font-semibold text-slate-900 whitespace-nowrap"
                  >{{ f.amount | number: '1.2-2' }}</span
                >
              </a>
              <button
                type="button"
                (click)="remove(f)"
                [attr.aria-label]="'Remove favorite ' + f.nickname"
                class="absolute top-1.5 right-1.5 h-6 w-6 rounded-full text-slate-400 hover:text-rose-600 hover:bg-rose-50 cursor-pointer"
              >
                ×
              </button>
            </li>
          }
        </ul>
      }
    </section>
  `,
})
export class FavoritesComponent implements OnInit {
  private readonly api = inject(WalletApiService);

  protected readonly favorites = signal<FavoriteTransfer[]>([]);
  protected readonly icon = recipientIcon;

  ngOnInit(): void {
    this.api.listFavorites().subscribe({ next: (list) => this.favorites.set(list) });
  }

  protected remove(f: FavoriteTransfer): void {
    this.api.deleteFavorite(f.id).subscribe({
      next: () => this.favorites.update((list) => list.filter((x) => x.id !== f.id)),
    });
  }
}
