import { problemOf } from '../../core/errors/http-error';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../../core/auth/auth.service';
import { AccountFacade } from './data-access/account.facade';
import { Router } from '@angular/router';

@Component({
  selector: 'app-change-password',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-5 sm:p-6">
      <h2 class="text-lg font-semibold text-slate-900" i18n="@@change-password.change-password">
        Change password
      </h2>
      <p class="text-sm text-slate-600 mb-4" i18n="@@change-password.you-will-be-signed-out-on">
        You will be signed out on every device and need to sign in again.
      </p>

      @if (errorMessage(); as error) {
        <div
          role="alert"
          class="mb-4 rounded-xl bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-700"
        >
          {{ error }}
        </div>
      }

      <form [formGroup]="form" (ngSubmit)="onSubmit()" class="space-y-4" novalidate>
        <div>
          <label
            for="currentPassword"
            class="block text-sm font-medium text-slate-700 mb-1"
            i18n="@@change-password.current-password"
            >Current password</label
          >
          <input
            id="currentPassword"
            type="password"
            autocomplete="current-password"
            formControlName="currentPassword"
            class="w-full rounded-xl border border-slate-300 px-3 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
          />
        </div>
        <div>
          <label
            for="newPassword"
            class="block text-sm font-medium text-slate-700 mb-1"
            i18n="@@change-password.new-password-min-8-characters"
            >New password (min 8 characters)</label
          >
          <input
            id="newPassword"
            type="password"
            autocomplete="new-password"
            formControlName="newPassword"
            class="w-full rounded-xl border border-slate-300 px-3 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
          />
        </div>
        <div>
          <label
            for="confirmPassword"
            class="block text-sm font-medium text-slate-700 mb-1"
            i18n="@@change-password.confirm-new-password"
            >Confirm new password</label
          >
          <input
            id="confirmPassword"
            type="password"
            autocomplete="new-password"
            formControlName="confirmPassword"
            class="w-full rounded-xl border border-slate-300 px-3 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
          />
        </div>
        <button
          type="submit"
          [disabled]="submitting()"
          class="px-4 py-2.5 rounded-xl text-sm font-semibold text-white bg-blue-600 hover:bg-blue-700 disabled:opacity-60 cursor-pointer"
        >
          @if (submitting()) {
            <ng-container i18n="@@change-password.saving">Saving…</ng-container>
          } @else {
            <ng-container i18n="@@change-password.change-password">Change password</ng-container>
          }
        </button>
      </form>
    </section>
  `,
})
export class ChangePasswordComponent {
  private readonly fb = inject(FormBuilder);
  private readonly data = inject(AccountFacade);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    currentPassword: ['', [Validators.required]],
    newPassword: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(128)]],
    confirmPassword: ['', [Validators.required]],
  });

  protected onSubmit(): void {
    const { currentPassword, newPassword, confirmPassword } = this.form.getRawValue();
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.errorMessage.set('Fill in every field; the new password needs at least 8 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      this.errorMessage.set('The new passwords do not match.');
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.data.changePassword(currentPassword, newPassword).subscribe({
      next: () => {
        this.submitting.set(false);
        // Every refresh token was revoked server-side: drop the local session and sign in again.
        this.auth.logout(false);
        void this.router.navigate(['/auth/login'], { queryParams: { passwordChanged: 1 } });
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        const body = problemOf(err);
        this.errorMessage.set(body?.detail ?? 'Unable to change the password.');
      },
    });
  }
}
