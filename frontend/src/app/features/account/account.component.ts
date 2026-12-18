import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AuthService } from '../../core/auth/auth.service';
import { ChangePasswordComponent } from './change-password.component';
import { LinkedAccountsComponent } from './linked-accounts.component';
import { ProfileComponent } from './profile.component';
import { TwoFactorComponent } from './two-factor.component';

@Component({
  selector: 'app-account',
  imports: [ProfileComponent, ChangePasswordComponent, LinkedAccountsComponent, TwoFactorComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-6">
      <header>
        <h1 class="text-2xl font-bold text-slate-900">Account</h1>
        @if (auth.user(); as user) {
          <p class="text-sm text-slate-600">{{ user.fullName }} &bull; {{ user.email }}</p>
        }
      </header>
      <app-profile />
      @if (!auth.isAdmin()) {
        <app-linked-accounts />
      }
      <app-change-password />
      <app-two-factor />
    </div>
  `,
})
export class AccountComponent {
  protected readonly auth = inject(AuthService);
}
