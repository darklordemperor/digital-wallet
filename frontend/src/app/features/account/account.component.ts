import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AuthService } from '../../core/auth/auth.service';
import { ChangePasswordComponent } from './change-password.component';
import { LinkedAccountsComponent } from './linked-accounts.component';
import { PasskeysComponent } from './passkeys.component';
import { ProfileComponent } from './profile.component';
import { SessionsComponent } from './sessions.component';
import { TwoFactorComponent } from './two-factor.component';
import { DesktopNotificationsComponent } from './desktop-notifications.component';
import { HasRoleDirective } from '../../shared/directives/has-role.directive';

@Component({
  selector: 'app-account',
  imports: [
    HasRoleDirective,
    ProfileComponent,
    ChangePasswordComponent,
    LinkedAccountsComponent,
    PasskeysComponent,
    SessionsComponent,
    TwoFactorComponent,
    DesktopNotificationsComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="flex flex-col gap-6">
      <header>
        <h1 class="text-2xl font-bold text-slate-900" i18n="@@account.account">Account</h1>
        @if (auth.user(); as user) {
          <p class="text-sm text-slate-600">{{ user.fullName }} &bull; {{ user.email }}</p>
        }
      </header>
      <app-profile />
      <ng-container *appHasRole="'USER'">
        <app-linked-accounts />
        <app-desktop-notifications />
      </ng-container>
      <app-change-password />
      <app-two-factor />
      <app-passkeys />
      <app-sessions />
    </div>
  `,
})
export class AccountComponent {
  protected readonly auth = inject(AuthService);
}
