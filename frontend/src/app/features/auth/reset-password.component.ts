import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { describeHttpError, problemOf } from '../../core/errors/http-error';
import { AuthCardComponent } from './auth-card.component';
import { takeLinkToken } from './link-token';

@Component({
  selector: 'app-reset-password',
  imports: [AuthCardComponent, ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-auth-card>
      <h1 class="mb-1 text-2xl font-bold text-slate-900" i18n="@@reset.title">New password</h1>
      @if (linkInvalid()) {
        <p role="alert" class="mt-4 text-sm text-red-700" i18n="@@auth-link.invalid">
          This link has expired or was used already.
        </p>
        <a
          routerLink="/auth/forgot"
          class="mt-2 inline-block text-sm font-semibold text-blue-700 hover:underline"
          i18n="@@reset.ask-again"
          >Ask for a new link</a
        >
      } @else {
        <p class="mb-6 text-sm text-slate-600" i18n="@@reset.subtitle">
          All devices will be signed out.
        </p>
        @if (error(); as message) {
          <p role="alert" class="mb-4 text-sm text-red-700">{{ message }}</p>
        }
        <form [formGroup]="form" (ngSubmit)="submit()" class="space-y-4" novalidate>
          <div>
            <label
              for="reset-password"
              class="mb-1.5 block text-sm font-medium text-slate-700"
              i18n="@@change-password.new-password-min-8-characters"
              >New password (min 8 characters)</label
            >
            <input
              id="reset-password"
              type="password"
              formControlName="password"
              autocomplete="new-password"
              class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
            @if (form.touched && form.invalid) {
              <p class="mt-1 text-xs text-red-600" i18n="@@reset.too-short">
                Use 8 to 128 characters.
              </p>
            }
          </div>
          <button
            type="submit"
            [disabled]="busy()"
            class="btn-wallet-primary min-h-12 w-full cursor-pointer rounded-xl px-4 py-3 text-sm font-semibold"
            i18n="@@reset.save"
          >
            Save password
          </button>
        </form>
      }
    </app-auth-card>
  `,
})
export class ResetPasswordComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly token = takeLinkToken();

  protected readonly linkInvalid = signal(!this.token);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(128)]],
  });

  protected submit(): void {
    if (this.form.invalid || !this.token) {
      this.form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.auth.resetPassword(this.token, this.form.getRawValue().password).subscribe({
      next: () => {
        // Whoever was signed in on this browser has no session any more.
        this.auth.logout(false);
        void this.router.navigate(['/auth/login'], { queryParams: { passwordChanged: 1 } });
      },
      error: (err: unknown) => {
        this.busy.set(false);
        if (problemOf(err)?.code === 'EMAIL_LINK_INVALID') {
          this.linkInvalid.set(true);
        } else {
          this.error.set(describeHttpError(err, 'Could not save the password.').message);
        }
      },
    });
  }
}
