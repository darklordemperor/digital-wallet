import { ChangeDetectionStrategy, Component, OnDestroy, OnInit, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth/auth.service';
import { NotificationStreamService } from '../core/notifications/notification-stream.service';
import { NotificationBellComponent } from '../shared/notifications/notification-bell.component';
import { ThbCurrencyPipe } from '../shared/money/thb-currency.pipe';
import { HasRoleDirective } from '../shared/directives/has-role.directive';
import { DesktopNotificationService } from '../core/notifications/desktop-notification.service';
import { LanguageSwitcherComponent } from '../core/i18n/language-switcher.component';

@Component({
  selector: 'app-shell',
  imports: [
    LanguageSwitcherComponent,
    HasRoleDirective,
    ThbCurrencyPipe,
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    NotificationBellComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-dvh flex flex-col">
      <!-- Unified Top Navigation Bar (Desktop/Tablet nav + Mobile header) -->
      <header
        class="sticky top-0 z-30 bg-white/95 backdrop-blur-md border-b border-slate-200/80 shadow-[0_1px_2px_rgba(15,23,42,0.03)]"
      >
        <div
          class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between gap-3"
        >
          <!-- Brand -->
          <a
            [routerLink]="auth.isAdmin() ? '/admin' : '/dashboard'"
            class="flex items-center gap-2.5 shrink-0 group"
          >
            <div
              class="h-9 w-9 rounded-xl bg-wallet-hero flex items-center justify-center text-white text-sm font-bold shadow-sm group-hover:opacity-95 transition-opacity"
            >
              DW
            </div>
            <div class="leading-tight">
              <p class="font-semibold text-slate-900 text-sm" i18n="@@app-shell.digital-wallet">
                Digital Wallet
              </p>
              <p class="hidden sm:block text-[11px] text-slate-500">
                @if (auth.isAdmin()) {
                  <ng-container i18n="@@app-shell.admin-backoffice">Admin Backoffice</ng-container>
                } @else {
                  <ng-container i18n="@@app-shell.thb-simulated">THB Simulated</ng-container>
                }
              </p>
            </div>
          </a>

          <!-- Desktop & Tablet Navigation (>= md) -->
          <nav
            class="hidden md:flex items-center gap-1"
            aria-label="Main navigation"
            i18n-aria-label="@@app-shell.main-navigation"
          >
            <ng-container *appHasRole="'ADMIN'">
              <a
                routerLink="/admin"
                routerLinkActive="bg-sky-50 text-blue-700 font-semibold ring-1 ring-inset ring-sky-200/80"
                class="flex items-center gap-2 px-3.5 py-2 rounded-xl text-sm text-slate-600 hover:bg-slate-100/80 hover:text-slate-900 transition-colors"
              >
                <svg
                  viewBox="0 0 24 24"
                  class="h-4 w-4 shrink-0"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  aria-hidden="true"
                >
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    d="M12 3 4.5 6v6c0 5 3.4 8.4 7.5 9 4.1-.6 7.5-4 7.5-9V6L12 3Z"
                  />
                </svg>
                <span i18n="@@nav.admin">Admin Console</span>
              </a>
              <a
                routerLink="/account"
                routerLinkActive="bg-sky-50 text-blue-700 font-semibold ring-1 ring-inset ring-sky-200/80"
                class="flex items-center gap-2 px-3.5 py-2 rounded-xl text-sm text-slate-600 hover:bg-slate-100/80 hover:text-slate-900 transition-colors"
              >
                <svg
                  viewBox="0 0 24 24"
                  class="h-4 w-4 shrink-0"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  aria-hidden="true"
                >
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    d="M15.75 7.5a3.75 3.75 0 1 1-7.5 0 3.75 3.75 0 0 1 7.5 0ZM4.5 20.25a7.5 7.5 0 0 1 15 0"
                  />
                </svg>
                <span i18n="@@nav.account">Account</span>
              </a> </ng-container
            ><ng-container *appHasRole="'USER'">
              <a
                routerLink="/dashboard"
                routerLinkActive="bg-sky-50 text-blue-700 font-semibold ring-1 ring-inset ring-sky-200/80"
                class="flex items-center gap-2 px-3.5 py-2 rounded-xl text-sm text-slate-600 hover:bg-slate-100/80 hover:text-slate-900 transition-colors"
              >
                <svg
                  viewBox="0 0 24 24"
                  class="h-4 w-4 shrink-0"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  aria-hidden="true"
                >
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    d="M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1v-9.5Z"
                  />
                </svg>
                <span i18n="@@nav.dashboard">Dashboard</span>
              </a>

              <a
                routerLink="/transfer"
                routerLinkActive="bg-sky-50 text-blue-700 font-semibold ring-1 ring-inset ring-sky-200/80"
                class="flex items-center gap-2 px-3.5 py-2 rounded-xl text-sm text-slate-600 hover:bg-slate-100/80 hover:text-slate-900 transition-colors"
              >
                <svg
                  viewBox="0 0 24 24"
                  class="h-4 w-4 shrink-0"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  aria-hidden="true"
                >
                  <path stroke-linecap="round" stroke-linejoin="round" d="M7 17 17 7m0 0H9m8 0v8" />
                </svg>
                <span i18n="@@nav.transfer">Transfer</span>
              </a>

              <a
                routerLink="/history"
                routerLinkActive="bg-sky-50 text-blue-700 font-semibold ring-1 ring-inset ring-sky-200/80"
                class="flex items-center gap-2 px-3.5 py-2 rounded-xl text-sm text-slate-600 hover:bg-slate-100/80 hover:text-slate-900 transition-colors"
              >
                <svg
                  viewBox="0 0 24 24"
                  class="h-4 w-4 shrink-0"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  aria-hidden="true"
                >
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    d="M12 8v4l2.5 2.5M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0Z"
                  />
                </svg>
                <span i18n="@@nav.history">History</span>
              </a>

              <a
                routerLink="/account"
                routerLinkActive="bg-sky-50 text-blue-700 font-semibold ring-1 ring-inset ring-sky-200/80"
                class="flex items-center gap-2 px-3.5 py-2 rounded-xl text-sm text-slate-600 hover:bg-slate-100/80 hover:text-slate-900 transition-colors"
              >
                <svg
                  viewBox="0 0 24 24"
                  class="h-4 w-4 shrink-0"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  aria-hidden="true"
                >
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    d="M15.75 7.5a3.75 3.75 0 1 1-7.5 0 3.75 3.75 0 0 1 7.5 0ZM4.5 20.25a7.5 7.5 0 0 1 15 0"
                  />
                </svg>
                <span i18n="@@nav.account">Account</span>
              </a>
            </ng-container>
          </nav>

          <!-- Right Actions -->
          <div class="flex items-center gap-2 shrink-0">
            <ng-container *appHasRole="'USER'">
              <a
                routerLink="/mailbox"
                routerLinkActive="bg-sky-100 text-blue-700 ring-1 ring-sky-200"
                aria-label="Mock mailbox"
                i18n-aria-label="@@app-shell.mock-mailbox"
                title="Mock mailbox (OTP)"
                i18n-title="@@app-shell.mock-mailbox-otp"
                class="hidden md:flex h-9 w-9 rounded-lg bg-slate-100 hover:bg-slate-200 text-slate-700 items-center justify-center transition-colors"
              >
                <svg viewBox="0 0 24 24" class="h-5 w-5" aria-hidden="true">
                  <path
                    fill="currentColor"
                    d="M4 5h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2Zm0 2v.4l8 5 8-5V7H4Zm16 2.75-7.47 4.67a1 1 0 0 1-1.06 0L4 9.75V17h16V9.75Z"
                  />
                </svg>
              </a>
              <app-notification-bell />
            </ng-container>
            <app-language-switcher />
            <button
              type="button"
              (click)="auth.logout()"
              class="px-3 py-1.5 rounded-lg text-xs font-medium text-slate-700 bg-slate-100 hover:bg-slate-200 min-h-9 transition-colors cursor-pointer"
              i18n="@@nav.signOut"
            >
              Sign out
            </button>
          </div>
        </div>
      </header>

      <!-- Main Content -->
      <main class="flex-1 pb-24 md:pb-10">
        <div class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-6 lg:py-8">
          <router-outlet />
        </div>
      </main>

      <!-- Live SSE Transfer Notification Toast (customer accounts only) -->
      @if (!auth.isAdmin() && notifications.latestNotification(); as notice) {
        <div
          role="status"
          aria-live="polite"
          class="fixed top-20 right-4 z-50 max-w-sm w-[calc(100%-2rem)] bg-white border border-emerald-200 shadow-lg rounded-2xl p-4 flex items-start justify-between gap-3"
        >
          <div>
            <p
              class="text-xs font-semibold uppercase tracking-wider text-emerald-700"
              i18n="@@app-shell.money-received"
            >
              Money Received
            </p>
            <p class="text-sm text-slate-900 mt-0.5">
              <span class="font-money font-bold text-emerald-700">
                +{{ notice.amount | thbCurrency }}
              </span>
              <span class="block text-slate-600">{{ notice.body }}</span>
            </p>
          </div>
          <button
            type="button"
            (click)="notifications.dismiss()"
            aria-label="Dismiss notification"
            i18n-aria-label="@@app-shell.dismiss-notification"
            class="text-slate-400 hover:text-slate-700 text-sm font-semibold px-1.5 py-0.5 cursor-pointer"
          >
            ✕
          </button>
        </div>
      }

      <!-- Mobile Bottom Navigation (< md) -->
      <nav
        aria-label="Mobile navigation"
        i18n-aria-label="@@app-shell.mobile-navigation"
        class="md:hidden fixed bottom-0 inset-x-0 z-30 bg-white/95 backdrop-blur-md border-t border-slate-200 shadow-[0_-4px_16px_rgba(15,23,42,0.06)] pb-[env(safe-area-inset-bottom)]"
      >
        <ng-container *appHasRole="'ADMIN'">
          <div class="grid grid-cols-2 items-center max-w-md mx-auto px-1 py-2">
            <a
              routerLink="/admin"
              routerLinkActive="text-blue-700 font-semibold"
              class="flex flex-col items-center justify-center gap-0.5 py-1 text-[11px] text-slate-500 hover:text-slate-900 transition-colors"
            >
              <svg
                viewBox="0 0 24 24"
                class="h-5 w-5"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                aria-hidden="true"
              >
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  d="M12 3 4.5 6v6c0 5 3.4 8.4 7.5 9 4.1-.6 7.5-4 7.5-9V6L12 3Z"
                />
              </svg>
              <span i18n="@@nav.admin">Admin Console</span>
            </a>
            <a
              routerLink="/account"
              routerLinkActive="text-blue-700 font-semibold"
              class="flex flex-col items-center justify-center gap-0.5 py-1 text-[11px] text-slate-500 hover:text-slate-900 transition-colors"
            >
              <svg
                viewBox="0 0 24 24"
                class="h-5 w-5"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                aria-hidden="true"
              >
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  d="M15.75 7.5a3.75 3.75 0 1 1-7.5 0 3.75 3.75 0 0 1 7.5 0ZM4.5 20.25a7.5 7.5 0 0 1 15 0"
                />
              </svg>
              <span i18n="@@nav.account">Account</span>
            </a>
          </div> </ng-container
        ><ng-container *appHasRole="'USER'">
          <div class="grid grid-cols-5 items-end max-w-md mx-auto px-1 pt-1.5 pb-2">
            <a
              routerLink="/dashboard"
              routerLinkActive="text-blue-700 font-semibold"
              class="flex flex-col items-center justify-center gap-0.5 py-1 text-[11px] text-slate-500 hover:text-slate-900 transition-colors"
            >
              <svg
                viewBox="0 0 24 24"
                class="h-5 w-5"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                aria-hidden="true"
              >
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  d="M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1v-9.5Z"
                />
              </svg>
              <span i18n="@@nav.dashboard">Dashboard</span>
            </a>

            <a
              routerLink="/history"
              routerLinkActive="text-blue-700 font-semibold"
              class="flex flex-col items-center justify-center gap-0.5 py-1 text-[11px] text-slate-500 hover:text-slate-900 transition-colors"
            >
              <svg
                viewBox="0 0 24 24"
                class="h-5 w-5"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                aria-hidden="true"
              >
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  d="M12 8v4l2.5 2.5M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0Z"
                />
              </svg>
              <span i18n="@@nav.history">History</span>
            </a>

            <!-- Center Primary Banking Action: Transfer -->
            <a
              routerLink="/transfer"
              routerLinkActive="text-blue-700 font-semibold"
              class="flex flex-col items-center justify-center gap-0.5 text-[11px] text-slate-600 -mt-5"
            >
              <span
                class="h-12 w-12 rounded-full bg-wallet-hero text-white shadow-md shadow-blue-600/25 ring-4 ring-white flex items-center justify-center transition-transform active:scale-95"
              >
                <svg
                  viewBox="0 0 24 24"
                  class="h-5 w-5"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2.2"
                  aria-hidden="true"
                >
                  <path stroke-linecap="round" stroke-linejoin="round" d="M7 17 17 7m0 0H9m8 0v8" />
                </svg>
              </span>
              <span i18n="@@nav.transfer">Transfer</span>
            </a>

            <a
              routerLink="/mailbox"
              routerLinkActive="text-blue-700 font-semibold"
              class="flex flex-col items-center justify-center gap-0.5 py-1 text-[11px] text-slate-500 hover:text-slate-900 transition-colors"
            >
              <svg
                viewBox="0 0 24 24"
                class="h-5 w-5"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                aria-hidden="true"
              >
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  d="M3 8l9 6 9-6M5 6h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2Z"
                />
              </svg>
              <span i18n="@@nav.mailbox">Mailbox</span>
            </a>

            <a
              routerLink="/account"
              routerLinkActive="text-blue-700 font-semibold"
              class="flex flex-col items-center justify-center gap-0.5 py-1 text-[11px] text-slate-500 hover:text-slate-900 transition-colors"
            >
              <svg
                viewBox="0 0 24 24"
                class="h-5 w-5"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                aria-hidden="true"
              >
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  d="M15.75 7.5a3.75 3.75 0 1 1-7.5 0 3.75 3.75 0 0 1 7.5 0ZM4.5 20.25a7.5 7.5 0 0 1 15 0"
                />
              </svg>
              <span i18n="@@nav.account">Account</span>
            </a>
          </div>
        </ng-container>
      </nav>
    </div>
  `,
})
export class AppShellComponent implements OnInit, OnDestroy {
  protected readonly auth = inject(AuthService);
  protected readonly notifications = inject(NotificationStreamService);
  // Eager: listens to the stream for background-tab desktop notifications once the user enabled them.
  protected readonly desktopNotifications = inject(DesktopNotificationService);

  ngOnInit(): void {
    if (!this.auth.isAdmin()) {
      this.notifications.connect();
    }
  }

  ngOnDestroy(): void {
    this.notifications.disconnect();
  }
}
