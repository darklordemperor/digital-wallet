import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../../core/auth/auth.service';
import { describeHttpError } from '../../core/errors/http-error';
import { AuthCardComponent } from './auth-card.component';

@Component({
  selector: 'app-forgot-password',
  imports: [AuthCardComponent, ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-auth-card>
      <h1 class="mb-1 text-2xl font-bold text-slate-900" i18n="@@forgot.title">
        Forgotten password
      </h1>
      @if (sent()) {
        <p role="status" class="mt-4 text-sm text-slate-700" i18n="@@forgot.sent">
          If this address has an account, a link is on its way. It works once, for 30 minutes.
        </p>
      } @else {
        <p class="mb-6 text-sm text-slate-600" i18n="@@forgot.subtitle">
          Enter your email address and we send you a link to choose a new password.
        </p>
        @if (error(); as message) {
          <p role="alert" class="mb-4 text-sm text-red-700">{{ message }}</p>
        }
        <form [formGroup]="form" (ngSubmit)="submit()" class="space-y-4" novalidate>
          <div>
            <label
              for="forgot-email"
              class="mb-1.5 block text-sm font-medium text-slate-700"
              i18n="@@login.email"
              >Email address</label
            >
            <input
              id="forgot-email"
              type="email"
              formControlName="email"
              autocomplete="email"
              class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
            @if (form.touched && form.invalid) {
              <p class="mt-1 text-xs text-red-600" i18n="@@login.enter-a-valid-email-address">
                Enter a valid email address.
              </p>
            }
          </div>
          <button
            type="submit"
            [disabled]="busy()"
            class="btn-wallet-primary min-h-12 w-full cursor-pointer rounded-xl px-4 py-3 text-sm font-semibold"
            i18n="@@forgot.send"
          >
            Send link
          </button>
        </form>
      }
    </app-auth-card>
  `,
})
export class ForgotPasswordComponent {
  private readonly auth = inject(AuthService);

  protected readonly busy = signal(false);
  protected readonly sent = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    this.auth.forgotPassword(this.form.getRawValue().email).subscribe({
      next: () => this.sent.set(true),
      error: (err: unknown) => {
        this.busy.set(false);
        this.error.set(describeHttpError(err, 'Could not send the link.').message);
      },
    });
  }
}
