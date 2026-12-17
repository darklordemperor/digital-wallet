import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnDestroy, OnInit, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../auth/auth.service';
import { NotificationStreamService } from '../services/notification-stream.service';

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, DecimalPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-dvh flex flex-col lg:flex-row">
      <!-- Desktop Sidebar -->
      <aside
        class="hidden lg:flex lg:flex-col lg:w-60 lg:fixed lg:inset-y-0 bg-white border-r border-slate-200 px-4 py-6"
      >
        <div class="flex items-center gap-3 px-2 mb-8">
          <div
            class="h-10 w-10 rounded-xl bg-wallet-hero flex items-center justify-center text-white font-bold shadow-sm"
          >
            DW
          </div>
          <div>
            <p class="font-semibold text-slate-900 leading-tight">Digital Wallet</p>
            <p class="text-xs text-slate-500">THB Simulated</p>
          </div>
        </div>

        <nav class="flex-1 space-y-1" aria-label="Main navigation">
          <a
            routerLink="/dashboard"
            routerLinkActive="bg-sky-50 text-blue-700 font-semibold"
            class="flex items-center gap-3 px-3 py-3 rounded-xl text-sm text-slate-600 hover:bg-slate-50 hover:text-slate-900 transition-colors"
          >
            <span>Dashboard</span>
          </a>
          <a
            routerLink="/transfer"
            routerLinkActive="bg-sky-50 text-blue-700 font-semibold"
            class="flex items-center gap-3 px-3 py-3 rounded-xl text-sm text-slate-600 hover:bg-slate-50 hover:text-slate-900 transition-colors"
          >
            <span>Transfer</span>
          </a>
          <a
            routerLink="/history"
            routerLinkActive="bg-sky-50 text-blue-700 font-semibold"
            class="flex items-center gap-3 px-3 py-3 rounded-xl text-sm text-slate-600 hover:bg-slate-50 hover:text-slate-900 transition-colors"
          >
            <span>History</span>
          </a>
          @if (auth.isAdmin()) {
            <a
              routerLink="/admin"
              routerLinkActive="bg-sky-50 text-blue-700 font-semibold"
              class="flex items-center gap-3 px-3 py-3 rounded-xl text-sm text-slate-600 hover:bg-slate-50 hover:text-slate-900 transition-colors"
            >
              <span>Admin</span>
            </a>
          }
        </nav>

        <div class="border-t border-slate-200 pt-4 mt-4">
          @if (auth.user(); as user) {
            <p class="text-sm font-medium text-slate-900 truncate px-2">{{ user.fullName }}</p>
            <p class="text-xs text-slate-500 truncate px-2 mb-3">{{ user.email }}</p>
          }
          <button
            type="button"
            (click)="auth.logout()"
            class="w-full px-3 py-2.5 rounded-xl text-sm font-medium text-slate-700 bg-slate-100 hover:bg-slate-200 transition-colors cursor-pointer"
          >
            Sign out
          </button>
        </div>
      </aside>

      <!-- Mobile Top Header -->
      <header
        class="lg:hidden sticky top-0 z-20 bg-white/90 backdrop-blur border-b border-slate-200 px-4 py-3 flex items-center justify-between"
      >
        <div class="flex items-center gap-2.5">
          <div
            class="h-8 w-8 rounded-lg bg-wallet-hero flex items-center justify-center text-white text-xs font-bold"
          >
            DW
          </div>
          <span class="font-semibold text-slate-900 text-sm">Digital Wallet</span>
        </div>
        <button
          type="button"
          (click)="auth.logout()"
          class="px-3 py-1.5 rounded-lg text-xs font-medium text-slate-700 bg-slate-100 hover:bg-slate-200 min-h-9 cursor-pointer"
        >
          Sign out
        </button>
      </header>

      <!-- Main Content -->
      <main class="flex-1 lg:pl-60 pb-24 lg:pb-10">
        <div class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-6 lg:py-8">
          <router-outlet />
        </div>
      </main>

      <!-- Live SSE Transfer Notification Toast -->
      @if (notifications.latestNotification(); as notice) {
        <div
          role="status"
          aria-live="polite"
          class="fixed top-4 right-4 z-50 max-w-sm w-[calc(100%-2rem)] bg-white border border-emerald-200 shadow-lg rounded-2xl p-4 flex items-start justify-between gap-3"
        >
          <div>
            <p class="text-xs font-semibold uppercase tracking-wider text-emerald-700">
              Money Received
            </p>
            <p class="text-sm text-slate-900 mt-0.5">
              <span class="font-money font-bold text-emerald-600">
                +{{ notice.amount | number: '1.2-2' }} {{ notice.currency }}
              </span>
              from {{ notice.senderEmail }}
            </p>
          </div>
          <button
            type="button"
            (click)="notifications.dismiss()"
            aria-label="Dismiss notification"
            class="text-slate-400 hover:text-slate-700 text-sm font-semibold px-1.5 py-0.5 cursor-pointer"
          >
            ✕
          </button>
        </div>
      }

      <!-- Mobile Bottom Navigation -->
      <nav
        aria-label="Mobile navigation"
        [class.grid-cols-4]="auth.isAdmin()"
        [class.grid-cols-3]="!auth.isAdmin()"
        class="lg:hidden fixed bottom-0 inset-x-0 z-20 bg-white border-t border-slate-200 grid"
      >
        <a
          routerLink="/dashboard"
          routerLinkActive="text-blue-700 font-semibold border-t-2 border-blue-600"
          class="flex flex-col items-center justify-center min-h-14 text-xs text-slate-600"
        >
          <span>Dashboard</span>
        </a>
        <a
          routerLink="/transfer"
          routerLinkActive="text-blue-700 font-semibold border-t-2 border-blue-600"
          class="flex flex-col items-center justify-center min-h-14 text-xs text-slate-600"
        >
          <span>Transfer</span>
        </a>
        <a
          routerLink="/history"
          routerLinkActive="text-blue-700 font-semibold border-t-2 border-blue-600"
          class="flex flex-col items-center justify-center min-h-14 text-xs text-slate-600"
        >
          <span>History</span>
        </a>
        @if (auth.isAdmin()) {
          <a
            routerLink="/admin"
            routerLinkActive="text-blue-700 font-semibold border-t-2 border-blue-600"
            class="flex flex-col items-center justify-center min-h-14 text-xs text-slate-600"
          >
            <span>Admin</span>
          </a>
        }
      </nav>
    </div>
  `,
})
export class AppShellComponent implements OnInit, OnDestroy {
  protected readonly auth = inject(AuthService);
  protected readonly notifications = inject(NotificationStreamService);

  ngOnInit(): void {
    this.notifications.connect();
  }

  ngOnDestroy(): void {
    this.notifications.disconnect();
  }
}
