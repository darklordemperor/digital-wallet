import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  DailySummaryItem,
  ProblemDetail,
  TransactionItem,
  WalletSummary,
} from '../../core/models/wallet.models';
import { NotificationStreamService } from '../../core/services/notification-stream.service';
import { WalletApiService } from '../../core/services/wallet-api.service';
import { FavoritesComponent } from '../favorites/favorites.component';
import { CardTopupSessionService } from './card-topup-session.service';
import { CardTopupComponent } from './card-topup.component';

@Component({
  selector: 'app-dashboard',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    DecimalPipe,
    DatePipe,
    FavoritesComponent,
    CardTopupComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-6">
      <!-- Page Heading -->
      <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
        <div>
          <h1 class="text-2xl font-bold text-slate-900">Dashboard</h1>
          <p class="text-sm text-slate-600">Your THB balance and latest ledger activity.</p>
        </div>
        <a
          routerLink="/transfer"
          class="btn-wallet-primary inline-flex items-center justify-center rounded-xl px-5 py-2.5 text-sm font-semibold min-h-11"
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
            <p class="text-xs uppercase tracking-widest text-sky-200 font-semibold">
              Available Balance
            </p>
            @if (loadingWallet()) {
              <div class="h-10 w-48 bg-white/20 rounded-lg animate-pulse mt-3"></div>
            } @else if (wallet(); as w) {
              <p class="font-money text-3xl sm:text-4xl font-bold mt-2 tracking-tight">
                {{ w.balance | number: '1.2-2' }}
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
            <span>Updated {{ w.updatedAt | date: 'short' }}</span>
          </div>
        }
      </section>

      <!-- Top-up Card (stacked below Available Balance so Credit Card 3DS never stretches the balance hero) -->
      <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6">
        <div class="flex items-center justify-between gap-2 mb-3">
          <div>
            <h2 class="text-base font-semibold text-slate-900">Top Up</h2>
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
          >
            Credit Card (3DS)
          </button>
        </div>

        @if (topupMode() === 'instant') {
          @if (topupSuccess(); as msg) {
            <div
              role="status"
              class="mb-4 rounded-xl bg-emerald-50 border border-emerald-200 px-3.5 py-2.5 text-xs text-emerald-800"
            >
              {{ msg }}
            </div>
          }
          @if (topupError(); as err) {
            <div
              role="alert"
              class="mb-4 rounded-xl bg-red-50 border border-red-200 px-3.5 py-2.5 text-xs text-red-700"
            >
              {{ err }}
            </div>
          }

          <div class="grid grid-cols-3 gap-2 mb-4">
            @for (preset of presetAmounts; track preset) {
              <button
                type="button"
                (click)="applyPreset(preset)"
                class="rounded-xl border border-slate-200 py-2 text-xs font-semibold text-slate-700 hover:border-blue-400 hover:text-blue-700 hover:bg-sky-50 transition-colors min-h-10 cursor-pointer"
              >
                +{{ preset | number }}
              </button>
            }
          </div>

          <form [formGroup]="topupForm" (ngSubmit)="submitTopup()" class="space-y-3" novalidate>
            <div>
              <label for="topup-amount" class="block text-xs font-medium text-slate-700 mb-1">
                Amount (THB)
              </label>
              <input
                id="topup-amount"
                type="number"
                step="0.01"
                min="0.01"
                formControlName="amount"
                class="font-money w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
            </div>
            <button
              type="submit"
              [disabled]="topupSubmitting() || topupForm.invalid"
              class="w-full btn-wallet-primary rounded-xl py-2.5 px-4 text-sm font-semibold min-h-11 cursor-pointer"
            >
              {{ topupSubmitting() ? 'Processing...' : 'Top Up Now' }}
            </button>
          </form>
        } @else {
          <app-card-topup (completed)="onCardTopupCompleted()" />
        }
      </section>

      <app-favorites />

      <!-- 7-Day Transfer In / Out Summary Chart (Kafka-powered) -->
      <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2 mb-5">
          <div>
            <h2 class="text-base font-semibold text-slate-900">7-Day Transfer Activity</h2>
            <p class="text-xs text-slate-500">Daily incoming and outgoing transfers (THB).</p>
          </div>
          <div class="flex items-center gap-4 text-xs font-medium text-slate-600">
            <span class="inline-flex items-center gap-1.5">
              <span class="h-2.5 w-2.5 rounded-sm bg-emerald-500"></span>
              In:
              <span class="font-money font-semibold text-emerald-700">{{
                totalIn7d() | number: '1.2-2'
              }}</span>
            </span>
            <span class="inline-flex items-center gap-1.5">
              <span class="h-2.5 w-2.5 rounded-sm bg-blue-600"></span>
              Out:
              <span class="font-money font-semibold text-blue-700">{{
                totalOut7d() | number: '1.2-2'
              }}</span>
            </span>
          </div>
        </div>

        <div class="grid grid-cols-7 gap-2 sm:gap-4 items-end h-40 pt-4 border-b border-slate-100">
          @for (day of dailySummary(); track day.date) {
            <div class="flex flex-col items-center gap-1.5 h-full justify-end">
              <div class="flex items-end gap-1 h-28 w-full justify-center">
                <div
                  class="w-3 sm:w-4 rounded-t-md bg-emerald-500/90 transition-all"
                  [style.height.%]="barHeight(day.totalIn)"
                  [title]="'In: ' + (day.totalIn | number: '1.2-2') + ' THB'"
                ></div>
                <div
                  class="w-3 sm:w-4 rounded-t-md bg-blue-600/90 transition-all"
                  [style.height.%]="barHeight(day.totalOut)"
                  [title]="'Out: ' + (day.totalOut | number: '1.2-2') + ' THB'"
                ></div>
              </div>
              <span class="text-[10px] sm:text-xs text-slate-500 font-medium">
                {{ day.date | date: 'MMM d' }}
              </span>
            </div>
          }
        </div>
      </section>

      <!-- Recent Transactions -->
      <section class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        <div class="px-6 py-4 border-b border-slate-200 flex items-center justify-between">
          <h2 class="text-base font-semibold text-slate-900">Recent Transactions</h2>
          <a routerLink="/history" class="text-sm font-semibold text-blue-700 hover:underline">
            View all
          </a>
        </div>

        @if (loadingTransactions()) {
          <div class="p-6 space-y-3">
            <div class="h-12 bg-slate-100 rounded-xl animate-pulse"></div>
            <div class="h-12 bg-slate-100 rounded-xl animate-pulse"></div>
          </div>
        } @else if (recentTransactions().length === 0) {
          <div class="p-8 text-center text-sm text-slate-500">
            No transactions yet. Top up your wallet to get started.
          </div>
        } @else {
          <ul class="divide-y divide-slate-100">
            @for (tx of recentTransactions(); track tx.id) {
              <li class="px-6 py-4 flex items-center justify-between gap-4">
                <div class="min-w-0">
                  <div class="flex items-center gap-2">
                    <span
                      [class]="
                        tx.direction === 'CREDIT'
                          ? 'bg-emerald-50 text-emerald-700'
                          : 'bg-red-50 text-red-700'
                      "
                      class="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold"
                    >
                      {{ formatType(tx.entryType) }}
                    </span>
                    <span class="text-xs text-slate-500">
                      {{ tx.createdAt | date: 'medium' }}
                    </span>
                  </div>
                  @if (tx.counterpartyEmail) {
                    <p class="text-sm text-slate-800 truncate mt-1">
                      {{ tx.direction === 'CREDIT' ? 'From' : 'To' }} {{ tx.counterpartyEmail }}
                    </p>
                  }
                  @if (tx.note) {
                    <p class="text-xs text-slate-500 truncate mt-0.5">{{ tx.note }}</p>
                  }
                </div>

                <div class="text-right shrink-0">
                  <p
                    [class]="tx.direction === 'CREDIT' ? 'text-emerald-600' : 'text-red-600'"
                    class="font-money text-sm sm:text-base font-semibold"
                  >
                    {{ tx.direction === 'CREDIT' ? '+' : '-' }}{{ tx.amount | number: '1.2-2' }}
                  </p>
                  <p class="font-money text-xs text-slate-500">
                    Bal: {{ tx.balanceAfter | number: '1.2-2' }}
                  </p>
                </div>
              </li>
            }
          </ul>
        }
      </section>
    </div>
  `,
})
export class DashboardComponent implements OnInit {
  private readonly api = inject(WalletApiService);
  private readonly notifications = inject(NotificationStreamService);
  private readonly fb = inject(FormBuilder);
  private readonly cardTopupSession = inject(CardTopupSessionService);

  protected readonly presetAmounts = [500, 1000, 5000];
  protected readonly topupMode = signal<'instant' | 'card'>(
    this.cardTopupSession.get() ? 'card' : 'instant',
  );
  protected readonly wallet = signal<WalletSummary | null>(null);
  protected readonly recentTransactions = signal<TransactionItem[]>([]);
  protected readonly dailySummary = signal<DailySummaryItem[]>([]);
  protected readonly loadingWallet = signal(true);
  protected readonly loadingTransactions = signal(true);
  protected readonly topupSubmitting = signal(false);
  protected readonly topupSuccess = signal<string | null>(null);
  protected readonly topupError = signal<string | null>(null);

  protected readonly totalIn7d = computed(() =>
    this.dailySummary().reduce((sum, item) => sum + item.totalIn, 0),
  );
  protected readonly totalOut7d = computed(() =>
    this.dailySummary().reduce((sum, item) => sum + item.totalOut, 0),
  );
  private readonly maxDailyAmount = computed(() => {
    const maxVal = this.dailySummary().reduce(
      (max, item) => Math.max(max, item.totalIn, item.totalOut),
      0,
    );
    return maxVal > 0 ? maxVal : 1;
  });

  protected readonly topupForm = this.fb.nonNullable.group({
    amount: [1000, [Validators.required, Validators.min(0.01)]],
  });

  private topupIdempotencyKey = this.api.generateIdempotencyKey('topup');

  constructor() {
    this.topupForm.valueChanges.subscribe(() => {
      this.topupIdempotencyKey = this.api.generateIdempotencyKey('topup');
    });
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

  protected onCardTopupCompleted(): void {
    this.refreshData();
  }

  protected applyPreset(amount: number): void {
    this.topupForm.controls.amount.setValue(amount);
    this.topupSuccess.set(null);
    this.topupError.set(null);
  }

  protected submitTopup(): void {
    if (this.topupForm.invalid) {
      this.topupForm.markAllAsTouched();
      return;
    }
    this.topupSubmitting.set(true);
    this.topupSuccess.set(null);
    this.topupError.set(null);

    const amount = Number(this.topupForm.controls.amount.value);
    this.api.topup(amount, this.topupIdempotencyKey).subscribe({
      next: (res) => {
        this.topupSubmitting.set(false);
        this.topupSuccess.set(`Credited ${res.amount.toFixed(2)} THB successfully.`);
        this.topupIdempotencyKey = this.api.generateIdempotencyKey('topup');
        this.refreshData();
      },
      error: (err: unknown) => {
        this.topupSubmitting.set(false);
        const detail =
          err instanceof HttpErrorResponse ? (err.error as ProblemDetail | null)?.detail : null;
        this.topupError.set(detail ?? 'Top-up failed. You can safely retry.');
      },
    });
  }

  protected barHeight(amount: number): number {
    if (amount <= 0) {
      return 4;
    }
    return Math.max(10, Math.round((amount / this.maxDailyAmount()) * 100));
  }

  protected formatType(type: TransactionItem['entryType']): string {
    switch (type) {
      case 'TOPUP':
        return 'Top Up';
      case 'TRANSFER_IN':
        return 'Received';
      case 'TRANSFER_OUT':
        return 'Sent';
      case 'REVERSAL_IN':
        return 'Refund';
      case 'REVERSAL_OUT':
        return 'Reversed';
    }
  }

  private refreshData(): void {
    this.loadingWallet.set(true);
    this.loadingTransactions.set(true);

    this.api.getMyWallet().subscribe({
      next: (w) => {
        this.wallet.set(w);
        this.loadingWallet.set(false);
      },
      error: () => this.loadingWallet.set(false),
    });

    this.api.getTransactions({ page: 0, size: 5 }).subscribe({
      next: (res) => {
        this.recentTransactions.set(res.items);
        this.loadingTransactions.set(false);
      },
      error: () => this.loadingTransactions.set(false),
    });

    this.api.getDailySummary(7).subscribe({
      next: (res) => this.dailySummary.set(res.items),
    });
  }
}
