import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { ProblemDetail } from '../../core/models/wallet.models';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-dvh grid grid-cols-1 lg:grid-cols-2">
      <!-- Brand Hero -->
      <section
        class="bg-wallet-hero text-white p-8 sm:p-12 flex flex-col justify-between relative overflow-hidden"
      >
        <div class="flex items-center gap-3">
          <div
            class="h-10 w-10 rounded-xl bg-white/15 backdrop-blur flex items-center justify-center font-bold"
          >
            DW
          </div>
          <span class="font-semibold tracking-tight text-lg">Digital Wallet</span>
        </div>

        <div class="my-10 lg:my-0 max-w-md">
          <p class="text-sky-200 text-xs uppercase tracking-widest font-semibold mb-3">
            Concurrency-Safe Ledger
          </p>
          <h1 class="text-3xl sm:text-4xl font-bold leading-tight mb-4">
            Instant THB transfers backed by strict ledger integrity.
          </h1>
          <p class="text-sky-100/90 text-sm sm:text-base leading-relaxed">
            Every top-up and transfer runs inside an idempotent, deadlock-free PostgreSQL
            transaction.
          </p>
        </div>

        <p class="text-xs text-sky-200/80">Simulated THB portfolio project &bull; Phase 1</p>
      </section>

      <!-- Login Form -->
      <section class="flex items-center justify-center p-6 sm:p-10 bg-slate-50">
        <div
          class="w-full max-w-md bg-white rounded-2xl border border-slate-200 shadow-sm p-6 sm:p-8"
        >
          <h2 class="text-2xl font-bold text-slate-900 mb-1">Welcome back</h2>
          <p class="text-sm text-slate-600 mb-6">
            Sign in to view your balance and transfer funds.
          </p>

          @if (errorMessage(); as error) {
            <div
              role="alert"
              class="mb-5 rounded-xl bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-700"
            >
              {{ error }}
            </div>
          }

          <form [formGroup]="form" (ngSubmit)="onSubmit()" class="space-y-4" novalidate>
            <div>
              <label for="login-email" class="block text-sm font-medium text-slate-700 mb-1.5">
                Email address
              </label>
              <input
                id="login-email"
                type="email"
                formControlName="email"
                autocomplete="email"
                class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
              />
              @if (form.controls.email.touched && form.controls.email.invalid) {
                <p class="mt-1 text-xs text-red-600">Enter a valid email address.</p>
              }
            </div>

            <div>
              <label for="login-password" class="block text-sm font-medium text-slate-700 mb-1.5">
                Password
              </label>
              <input
                id="login-password"
                type="password"
                formControlName="password"
                autocomplete="current-password"
                class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
              />
              @if (form.controls.password.touched && form.controls.password.invalid) {
                <p class="mt-1 text-xs text-red-600">Password is required.</p>
              }
            </div>

            <button
              type="submit"
              [disabled]="submitting()"
              class="w-full btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer"
            >
              {{ submitting() ? 'Signing in...' : 'Sign in' }}
            </button>
          </form>

          <p class="mt-6 text-center text-sm text-slate-600">
            New to Digital Wallet?
            <a routerLink="/auth/register" class="font-semibold text-blue-700 hover:underline">
              Create an account
            </a>
          </p>
        </div>
      </section>
    </div>
  `,
})
export class LoginComponent {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]],
  });

  protected onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);

    const { email, password } = this.form.getRawValue();
    this.auth.login(email, password).subscribe({
      next: () => {
        this.submitting.set(false);
        void this.router.navigate(['/dashboard']);
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        this.errorMessage.set(
          extractErrorMessage(err, 'Unable to sign in. Check your credentials.'),
        );
      },
    });
  }
}

function extractErrorMessage(err: unknown, fallback: string): string {
  if (err instanceof HttpErrorResponse) {
    const body = err.error as ProblemDetail | null;
    if (body?.detail) {
      return body.detail;
    }
  }
  return fallback;
}
