import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LanguageSwitcherComponent } from '../../core/i18n/language-switcher.component';

/** The frame of the small pages around signing in. */
@Component({
  selector: 'app-auth-card',
  imports: [LanguageSwitcherComponent, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="flex min-h-dvh items-center justify-center bg-slate-50 p-6">
      <div
        class="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8"
      >
        <div class="mb-4 flex justify-end"><app-language-switcher /></div>
        <ng-content />
        <p class="mt-6 text-center text-sm">
          <a
            routerLink="/auth/login"
            class="font-semibold text-blue-700 hover:underline"
            i18n="@@login.back-to-sign-in"
            >Back to sign in</a
          >
        </p>
      </div>
    </main>
  `,
})
export class AuthCardComponent {}
