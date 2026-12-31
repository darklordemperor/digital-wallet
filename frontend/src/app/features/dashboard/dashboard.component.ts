import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { DailySummaryItemEntity } from '../../domain/entities/wallet/wallet.entity';
import { TransactionEntity } from '../../domain/entities/wallet/transaction.entity';
import { NotificationStreamService } from '../../core/notifications/notification-stream.service';
import { DashboardFacade } from './data-access/dashboard.facade';
import { FavoritesComponent } from './favorites/favorites.component';
import { CardTopupSessionService } from './data-access/card-topup-session.service';
import { CardTopupComponent } from './card-topup.component';
import { InstantTopupComponent } from './instant-topup.component';
import { RecentTransactionsComponent } from './ui/recent-transactions.component';
import { TransferActivityChartComponent } from './ui/transfer-activity-chart.component';
import { ToastService } from '../../core/errors/toast.service';
import { ThbCurrencyPipe } from '../../shared/money/thb-currency.pipe';
import { WalletFacade } from '../../core/state/wallet';
import { SkeletonComponent } from '../../shared/ui/skeleton.component';

@Component({
  selector: 'app-dashboard',
  imports: [
    ThbCurrencyPipe,
    RouterLink,
    DatePipe,
    FavoritesComponent,
    CardTopupComponent,
    InstantTopupComponent,
    TransferActivityChartComponent,
    RecentTransactionsComponent,
    SkeletonComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-6">
      <!-- Page Heading -->
      <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
        <div>
          <h1 class="text-2xl font-bold text-slate-900" i18n="@@dashboard.dashboard">Dashboard</h1>
          <p class="text-sm text-slate-600" i18n="@@dashboard.your-thb-balance-and-latest-ledger">
            Your THB balance and latest ledger activity.
          </p>
        </div>
        <a
          routerLink="/transfer"
          class="btn-wallet-primary inline-flex items-center justify-center rounded-xl px-5 py-2.5 text-sm font-semibold min-h-11"
          i18n="@@dashboard.send-money"
        >
          Send Money
        </a>
      </div>

      <!-- Balance Hero Card -->
      <section
        class="bg-wallet-hero text-white rounded-2xl p-6 sm:p-8 shadow-md flex flex-col justify-between min-h-44"
      >
        <div class="flex items-start justify-between gap-4">
          <div>
            <p
              class="text-xs uppercase tracking-widest text-sky-200 font-semibold"
              i18n="@@dashboard.available-balance"
            >
              Available Balance
            </p>
            @if (loadingWallet()) {
              <app-skeleton variant="balance" />
            } @else if (walletError() && !wallet()) {
              <p class="mt-2 text-sm text-sky-100" role="alert">{{ walletError() }}</p>
            } @else if (wallet(); as w) {
              <p class="font-money text-3xl sm:text-4xl font-bold mt-2 tracking-tight">
                {{ w.balance | thbCurrency: 'none' }}
                <span class="text-lg font-medium text-sky-200">{{ w.currency }}</span>
              </p>
            }
          </div>
          @if (wallet(); as w) {
            <span
              class="px-3 py-1 rounded-full text-xs font-semibold bg-white/15 text-sky-100 backdrop-blur"
            >
              {{ w.status }}
            </span>
          }
        </div>

        @if (wallet(); as w) {
          <div
            class="mt-8 pt-4 border-t border-white/15 flex flex-wrap items-center justify-between gap-2 text-xs text-sky-100/90"
          >
            <span>{{ w.fullName }} &bull; {{ w.email }}</span>
            <span i18n="@@dashboard.updated">Updated {{ w.updatedAt | date: 'short' }}</span>
          </div>
        }
      </section>

      <!-- Top-up Card (stacked below Available Balance so Credit Card 3DS never stretches the balance hero) -->
      <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6">
        <div class="flex items-center justify-between gap-2 mb-3">
          <div>
            <h2 class="text-base font-semibold text-slate-900" i18n="@@dashboard.top-up">Top Up</h2>
            <p class="text-xs text-slate-500">
              {{
                topupMode() === 'instant'
                  ? 'Credit your wallet instantly with idempotency.'
                  : 'Simulated credit card with 3DS OTP & signed webhook.'
              }}
            </p>
          </div>
        </div>

        <div
          class="grid grid-cols-2 gap-1.5 rounded-xl bg-slate-100 p-1 mb-4"
          role="tablist"
          aria-label="Top up method"
          i18n-aria-label="@@dashboard.top-up-method"
        >
          <button
            type="button"
            role="tab"
            [attr.aria-selected]="topupMode() === 'instant'"
            (click)="topupMode.set('instant')"
            [class]="
              topupMode() === 'instant'
                ? 'bg-white text-slate-900 shadow-xs font-semibold'
                : 'text-slate-600 hover:text-slate-900'
            "
            class="rounded-lg py-1.5 text-xs transition-colors cursor-pointer"
            i18n="@@dashboard.instant"
          >
            Instant
          </button>
          <button
            type="button"
            role="tab"
            [attr.aria-selected]="topupMode() === 'card'"
            (click)="topupMode.set('card')"
            [class]="
              topupMode() === 'card'
                ? 'bg-white text-slate-900 shadow-xs font-semibold'
                : 'text-slate-600 hover:text-slate-900'
            "
            class="rounded-lg py-1.5 text-xs transition-colors cursor-pointer"
            i18n="@@dashboard.credit-card-3ds"
          >
            Credit Card (3DS)
          </button>
        </div>

        @if (topupMode() === 'instant') {
          <app-instant-topup (completed)="refreshData()" />
        } @else {
          <app-card-topup (completed)="refreshData()" />
        }
      </section>

      <app-favorites />

      <!-- 7-Day Transfer In / Out Summary Chart (Kafka-powered) -->
      <app-transfer-activity-chart [days]="dailySummary()" />

      <!-- Recent Transactions -->
      <app-recent-transactions
        [transactions]="recentTransactions()"
        [loading]="loadingTransactions()"
      />
    </div>
  `,
})
export class DashboardComponent implements OnInit {
  private readonly data = inject(DashboardFacade);
  private readonly toasts = inject(ToastService);
  private readonly notifications = inject(NotificationStreamService);
  private readonly cardTopupSession = inject(CardTopupSessionService);

  protected readonly topupMode = signal<'instant' | 'card'>(
    this.cardTopupSession.get() ? 'card' : 'instant',
  );
  private readonly walletFacade = inject(WalletFacade);
  protected readonly wallet = this.walletFacade.wallet;
  protected readonly walletError = this.walletFacade.error;
  protected readonly recentTransactions = signal<readonly TransactionEntity[]>([]);
  protected readonly dailySummary = signal<readonly DailySummaryItemEntity[]>([]);
  protected readonly loadingWallet = computed(
    () => this.walletFacade.loading() && this.wallet() === null,
  );
  protected readonly loadingTransactions = signal(true);

  constructor() {
    // Auto-refresh balance, ledger, and chart when a live SSE transfer arrives
    effect(() => {
      if (this.notifications.latestNotification()) {
        this.refreshData();
      }
    });
  }

  ngOnInit(): void {
    this.refreshData();
  }

  protected refreshData(): void {
    this.loadingTransactions.set(true);
    this.walletFacade.load();

    this.data.getTransactions({ page: 0, size: 5 }).subscribe({
      next: (res) => {
        this.recentTransactions.set(res.items);
        this.loadingTransactions.set(false);
      },
      error: (err: unknown) => {
        this.loadingTransactions.set(false);
        this.toasts.reportUnlessGlobal(err, 'Could not load recent transactions.');
      },
    });

    this.data.getDailySummary(7).subscribe({
      next: (res) => this.dailySummary.set(res.items),
    });
  }
}
