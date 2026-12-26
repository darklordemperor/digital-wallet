import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FavoriteTransferEntity } from '../../../domain/entities/transfer/transfer.entity';
import { recipientIcon } from '../../../shared/recipient/recipient-icon';
import { FavoritesFacade } from '../data-access/favorites.facade';
import { ThbCurrencyPipe } from '../../../shared/money/thb-currency.pipe';
import { SkeletonComponent } from '../../../shared/ui/skeleton.component';

/** Dashboard row of favorite transfers; each opens the Transfer page pre-filled. */
@Component({
  selector: 'app-favorites',
  imports: [ThbCurrencyPipe, RouterLink, SkeletonComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="bg-white rounded-2xl border border-slate-200 shadow-sm p-5 sm:p-6"
      aria-labelledby="favorites-title"
    >
      <div class="flex items-baseline justify-between gap-2 mb-3">
        <h2
          id="favorites-title"
          class="text-base font-semibold text-slate-900"
          i18n="@@favorites.favorites"
        >
          ★ Favorites
        </h2>
        <span class="text-xs text-slate-500" i18n="@@favorites.add-one-from-any-transfer-receipt"
          >Add one from any transfer receipt</span
        >
      </div>

      @if (loading()) {
        <app-skeleton variant="cards" [rows]="3" />
      } @else if (favorites().length === 0) {
        <p
          class="text-sm text-slate-500"
          data-testid="favorites-empty"
          i18n="@@favorites.no-favorites-yet-after-a-transfer"
        >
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
                  loading="lazy"
                  decoding="async"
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
                  >{{ f.amount | thbCurrency: 'none' }}</span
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
  private readonly data = inject(FavoritesFacade);

  protected readonly favorites = signal<readonly FavoriteTransferEntity[]>([]);
  protected readonly loading = signal(true);
  protected readonly icon = recipientIcon;

  ngOnInit(): void {
    this.data.listFavorites().subscribe({
      next: (list) => {
        this.favorites.set(list);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  protected remove(f: FavoriteTransferEntity): void {
    this.data.deleteFavorite(f.id).subscribe({
      next: () => this.favorites.update((list) => list.filter((x) => x.id !== f.id)),
    });
  }
}
